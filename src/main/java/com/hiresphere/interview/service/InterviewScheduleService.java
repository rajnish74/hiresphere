package com.hiresphere.interview.service;

import com.hiresphere.application.dto.RecruiterApplicationResponse;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.service.JobApplicationService;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.interview.dto.InterviewResponse;
import com.hiresphere.interview.dto.ProposeInterviewRequest;
import com.hiresphere.interview.entity.Interview;
import com.hiresphere.interview.entity.InterviewSlot;
import com.hiresphere.interview.entity.InterviewStatus;
import com.hiresphere.interview.repository.InterviewRepository;
import com.hiresphere.interviewroom.service.InterviewRoomHub;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.EmailService;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.notification.stream.NotificationStreamHub;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.user.service.UserService;
import com.hiresphere.webhook.WebhookDispatcher;
import com.hiresphere.webhook.WebhookEventType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InterviewScheduleService {

    private static final Set<ApplicationStatus> CLOSED_STATUSES = Set.of(
            ApplicationStatus.REJECTED,
            ApplicationStatus.WITHDRAWN,
            ApplicationStatus.HIRED
    );

    public record IcsDownload(String filename, byte[] content) {
    }

    private final InterviewRepository interviewRepository;
    private final JobApplicationService applicationService;
    private final NotificationStreamHub streamHub;
    private final InterviewRoomHub roomHub;
    private final EmailService emailService;
    private final UserService userService;
    private final InAppNotificationService notificationService;
    private final CompanyRepository companyRepository;
    private final WebhookDispatcher webhookDispatcher;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Transactional
    public InterviewResponse propose(Long recruiterId, Long applicationId, ProposeInterviewRequest req) {
        RecruiterApplicationResponse app = applicationService.getForRecruiter(recruiterId, applicationId);

        if (CLOSED_STATUSES.contains(app.status())) {
            throw new BadRequestException("Cannot schedule an interview for a closed application.");
        }

        Instant threshold = Instant.now().minusSeconds(60);

        for (ProposeInterviewRequest.SlotOption slot : req.slots()) {
            if (!slot.endsAt().isAfter(slot.startsAt())) {
                throw new BadRequestException("Each slot's end time must be after its start time.");
            }
            if (slot.startsAt().isBefore(threshold)) {
                throw new BadRequestException("Interview slots must be in the future.");
            }
        }

        String roomCode = generateRoomCode();
        String customLink = blankToNull(req.meetingLink());

        Interview interview = new Interview();
        interview.setApplicationId(app.id());
        interview.setRecruiterUserId(recruiterId);
        interview.setCandidateUserId(app.candidateUserId());
        interview.setJobTitle(app.jobTitle());
        interview.setCandidateName(app.candidateName());
        interview.setRoundTitle(req.roundTitle().trim());
        interview.setRoomCode(roomCode);
        interview.setMeetingLink(customLink != null ? customLink : buildRoomUrl(roomCode));
        interview.setNotes(blankToNull(req.notes()));
        interview.setStatus(InterviewStatus.PROPOSED);

        for (ProposeInterviewRequest.SlotOption slot : req.slots()) {
            interview.addSlot(slot.startsAt(), slot.endsAt());
        }

        Interview saved = interviewRepository.save(interview);

        notificationService.create(
                app.candidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Interview Slots Proposed: " + saved.getRoundTitle(),
                saved.getJobTitle(),
                "Pick your preferred time slot to confirm the interview.",
                NotificationTarget.APPLICATION,
                saved.getApplicationId()
        );

        streamHub.nudge(app.candidateUserId());
        companyRepository.findByOwnerId(recruiterId).ifPresent(company ->
                webhookDispatcher.dispatch(company.getId(), WebhookEventType.INTERVIEW_SCHEDULED, Map.of(
                        "interviewId", saved.getId(),
                        "applicationId", saved.getApplicationId(),
                        "candidateName", saved.getCandidateName(),
                        "jobTitle", saved.getJobTitle(),
                        "roundTitle", saved.getRoundTitle()
                )));
        return InterviewResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> listForRecruiter(Long recruiterId, Long applicationId) {
        applicationService.getForRecruiter(recruiterId, applicationId);
        return interviewRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId)
                .stream()
                .map(InterviewResponse::from)
                .toList();
    }

    @Transactional
    public InterviewResponse completeByRecruiter(Long recruiterId, Long interviewId) {
        Interview interview = interviewRepository.findByIdAndRecruiterUserId(interviewId, recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("Cannot complete a cancelled interview.");
        }
        if (interview.getStatus() == InterviewStatus.COMPLETED) {
            return InterviewResponse.from(interview);
        }

        interview.setStatus(InterviewStatus.COMPLETED);
        roomHub.closeRoom(interviewId);

        notificationService.create(
                interview.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Interview Completed: " + interview.getRoundTitle(),
                interview.getJobTitle(),
                "Your interview session has been marked as completed.",
                NotificationTarget.APPLICATION,
                interview.getApplicationId()
        );

        streamHub.nudge(interview.getCandidateUserId());
        streamHub.nudge(recruiterId);

        return InterviewResponse.from(interview);
    }

    @Transactional
    public InterviewResponse cancelByRecruiter(Long recruiterId, Long interviewId, String reason) {
        Interview interview = interviewRepository.findByIdAndRecruiterUserId(interviewId, recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            return InterviewResponse.from(interview);
        }

        if ("COMPLETED".equals(interview.getStatus().name())) {
            throw new BadRequestException("Completed interviews cannot be cancelled.");
        }

        boolean alreadyEnded = interview.getStatus() == InterviewStatus.CONFIRMED
                && interview.getSlots().stream()
                .anyMatch(s -> s.isSelected() && s.getEndsAt() != null
                        && s.getEndsAt().isBefore(Instant.now()));
        if (alreadyEnded) {
            throw new BadRequestException("This interview session has already ended and cannot be cancelled.");
        }

        interview.setStatus(InterviewStatus.CANCELLED);
        roomHub.closeRoom(interviewId);
        streamHub.nudge(interview.getCandidateUserId());

        String cleanReason = blankToNull(reason);
        var candidate = userService.getById(interview.getCandidateUserId());

        notificationService.create(
                interview.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Interview Cancelled: " + interview.getRoundTitle(),
                interview.getJobTitle(),
                cleanReason != null ? "Reason: " + cleanReason : "Cancelled by recruiter",
                NotificationTarget.APPLICATION,
                interview.getApplicationId()
        );

        emailService.send(
                candidate.email(),
                "Interview Cancelled: " + interview.getRoundTitle(),
                "interview-cancelled",
                Map.of(
                        "recipientName", candidate.fullName(),
                        "roundTitle", interview.getRoundTitle(),
                        "jobTitle", interview.getJobTitle(),
                        "reason", cleanReason != null ? cleanReason : ""
                )
        );

        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> listForCandidate(Long candidateId, Long applicationId) {
        applicationService.getMine(candidateId, applicationId);
        return interviewRepository.findByApplicationIdOrderByCreatedAtDesc(applicationId)
                .stream()
                .map(InterviewResponse::from)
                .toList();
    }

    @Transactional
    public InterviewResponse confirmSlot(Long candidateId, Long interviewId, Long slotId) {
        Interview interview = interviewRepository.findByIdAndCandidateUserId(interviewId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        if (interview.getStatus() == InterviewStatus.CANCELLED) {
            throw new BadRequestException("This interview has been cancelled.");
        }
        if (interview.getStatus() == InterviewStatus.COMPLETED) {
            throw new BadRequestException("This interview has already been completed.");
        }
        if (interview.getStatus() == InterviewStatus.CONFIRMED) {
            throw new BadRequestException("An interview slot is already confirmed.");
        }

        InterviewSlot chosen = interview.getSlots().stream()
                .filter(s -> s.getId().equals(slotId))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Selected slot does not belong to this interview."));

        interview.getSlots().forEach(s -> s.setSelected(s.getId().equals(slotId)));
        interview.setConfirmedSlotId(chosen.getId());
        interview.setStatus(InterviewStatus.CONFIRMED);

        if (interview.getMeetingLink() == null) {
            interview.setMeetingLink(buildRoomUrl(interview.getRoomCode()));
        }

        streamHub.nudge(interview.getRecruiterUserId());

        String roomUrl = interview.getMeetingLink();
        String slotLabel = DateTimeFormatter
                .ofPattern("EEE, dd MMM yyyy · hh:mm a 'UTC'")
                .withZone(ZoneOffset.UTC)
                .format(chosen.getStartsAt());

        var candidate = userService.getById(candidateId);
        var recruiter = userService.getById(interview.getRecruiterUserId());

        String subject = "Interview Confirmed: "
                + interview.getRoundTitle()
                + " (" + interview.getJobTitle() + ")";

        emailService.send(
                candidate.email(),
                subject,
                "interview-confirmed",
                Map.of(
                        "recipientName", candidate.fullName(),
                        "roundTitle", interview.getRoundTitle(),
                        "jobTitle", interview.getJobTitle(),
                        "slotTime", slotLabel,
                        "roomUrl", roomUrl
                )
        );

        emailService.send(
                recruiter.email(),
                subject,
                "interview-confirmed",
                Map.of(
                        "recipientName", recruiter.fullName(),
                        "roundTitle", interview.getRoundTitle(),
                        "jobTitle", interview.getJobTitle(),
                        "slotTime", slotLabel,
                        "roomUrl", roomUrl
                )
        );

        return InterviewResponse.from(interview);
    }

    @Transactional(readOnly = true)
    public IcsDownload downloadIcs(Long userId, Long interviewId) {
        Interview interview = interviewRepository.findWithSlotsById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found"));

        boolean authorized = interview.getRecruiterUserId().equals(userId)
                || interview.getCandidateUserId().equals(userId);

        if (!authorized) {
            throw new ResourceNotFoundException("Interview not found");
        }
        if (interview.getStatus() != InterviewStatus.CONFIRMED) {
            throw new BadRequestException("Calendar invite is available only after a slot is confirmed.");
        }

        InterviewSlot slot = interview.getSlots().stream()
                .filter(InterviewSlot::isSelected)
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Confirmed interview slot not found."));

        String safeTitle = interview.getRoundTitle().replaceAll("[^a-zA-Z0-9-_]+", "_");
        String filename = "HireSphere_" + safeTitle + "_" + interview.getId() + ".ics";

        return new IcsDownload(filename, IcsGenerator.build(interview, slot));
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> listAllForRecruiter(Long recruiterId) {
        return interviewRepository.findByRecruiterUserIdOrderByCreatedAtDesc(recruiterId)
                .stream()
                .map(InterviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InterviewResponse> listAllForCandidate(Long candidateId) {
        return interviewRepository.findByCandidateUserIdOrderByCreatedAtDesc(candidateId)
                .stream()
                .map(InterviewResponse::from)
                .toList();
    }

    private String generateRoomCode() {
        String raw = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return "hs-" + raw.substring(0, 4) + "-" + raw.substring(4, 8);
    }

    private String buildRoomUrl(String roomCode) {
        return frontendUrl.replaceAll("/$", "") + "/interview-room/" + roomCode;
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}