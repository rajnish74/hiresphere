package com.hiresphere.outreach.service;

import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.outreach.dto.*;
import com.hiresphere.outreach.entity.OutreachDeliveryLog;
import com.hiresphere.outreach.entity.OutreachEnrollment;
import com.hiresphere.outreach.entity.OutreachSequence;
import com.hiresphere.outreach.entity.OutreachSequenceStep;
import com.hiresphere.outreach.repository.OutreachDeliveryLogRepository;
import com.hiresphere.outreach.repository.OutreachEnrollmentRepository;
import com.hiresphere.outreach.repository.OutreachSequenceRepository;
import com.hiresphere.outreach.repository.OutreachSequenceStepRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutreachSequenceService {

    private static final Set<String> VALID_SEQ_STATUS = Set.of("ACTIVE", "PAUSED");
    private static final Set<String> VALID_ENROLL_STATUS = Set.of("ACTIVE", "PAUSED", "REPLIED", "STOPPED");

    private final OutreachSequenceRepository sequenceRepository;
    private final OutreachSequenceStepRepository stepRepository;
    private final OutreachEnrollmentRepository enrollmentRepository;
    private final OutreachDeliveryLogRepository deliveryLogRepository;
    private final CompanyRepository companyRepository;
    private final OutreachMailerService mailerService;

    @Transactional(readOnly = true)
    public List<OutreachSequenceDto> listForRecruiter(Long recruiterUserId) {
        return sequenceRepository.findByRecruiterUserIdOrderByCreatedAtDesc(recruiterUserId)
                .stream()
                .map(this::toSequenceDto)
                .toList();
    }

    @Transactional
    public OutreachSequenceDto createSequence(Long recruiterUserId, CreateOutreachSequenceRequest req) {
        Company company = companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new BadRequestException("Complete your company profile before creating outreach sequences."));

        OutreachSequence seq = new OutreachSequence();
        seq.setCompanyId(company.getId());
        seq.setRecruiterUserId(recruiterUserId);
        seq.setName(req.name().trim());
        seq.setJobTitle(req.jobTitle().trim());
        seq.setStatus("ACTIVE");
        OutreachSequence saved = sequenceRepository.save(seq);

        int order = 1;
        for (CreateOutreachSequenceRequest.StepInput input : req.steps()) {
            OutreachSequenceStep step = new OutreachSequenceStep();
            step.setSequenceId(saved.getId());
            step.setStepOrder(order++);
            step.setDelayDays(Math.max(0, input.delayDays()));
            step.setSubjectTemplate(input.subjectTemplate().trim());
            step.setBodyTemplate(input.bodyTemplate().trim());
            stepRepository.save(step);
        }

        return toSequenceDto(saved);
    }

    @Transactional
    public OutreachSequenceDto updateSequenceStatus(Long recruiterUserId, Long sequenceId, String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!VALID_SEQ_STATUS.contains(normalized)) {
            throw new BadRequestException("Status must be ACTIVE or PAUSED");
        }
        OutreachSequence seq = requireOwnedSequence(recruiterUserId, sequenceId);
        seq.setStatus(normalized);
        return toSequenceDto(sequenceRepository.save(seq));
    }

    @Transactional
    public void deleteSequence(Long recruiterUserId, Long sequenceId) {
        OutreachSequence seq = requireOwnedSequence(recruiterUserId, sequenceId);
        sequenceRepository.delete(seq);
    }

    @Transactional(readOnly = true)
    public List<OutreachEnrollmentDto> listEnrollments(Long recruiterUserId, Long sequenceId) {
        OutreachSequence seq = requireOwnedSequence(recruiterUserId, sequenceId);
        int totalSteps = stepRepository.findBySequenceIdOrderByStepOrderAsc(seq.getId()).size();
        return enrollmentRepository.findBySequenceIdOrderByCreatedAtDesc(seq.getId())
                .stream()
                .map(e -> toEnrollmentDto(e, totalSteps))
                .toList();
    }

    @Transactional
    public OutreachEnrollmentDto enrollCandidate(Long recruiterUserId, Long sequenceId, EnrollCandidateRequest req) {
        OutreachSequence seq = requireOwnedSequence(recruiterUserId, sequenceId);
        String email = req.candidateEmail().trim().toLowerCase();
        if (enrollmentRepository.existsBySequenceIdAndCandidateEmailIgnoreCase(seq.getId(), email)) {
            throw new BadRequestException("Candidate is already enrolled in this sequence.");
        }
        List<OutreachSequenceStep> steps = stepRepository.findBySequenceIdOrderByStepOrderAsc(seq.getId());
        if (steps.isEmpty()) {
            throw new BadRequestException("Sequence has no steps.");
        }

        OutreachEnrollment enrollment = new OutreachEnrollment();
        enrollment.setSequenceId(seq.getId());
        enrollment.setRecruiterUserId(recruiterUserId);
        enrollment.setCandidateName(req.candidateName().trim());
        enrollment.setCandidateEmail(email);
        enrollment.setCurrentStepOrder(0);
        enrollment.setStatus("ACTIVE");
        enrollment.setNextSendAt(Instant.now());

        OutreachEnrollment saved = enrollmentRepository.save(enrollment);
        return toEnrollmentDto(saved, steps.size());
    }

    @Transactional
    public OutreachEnrollmentDto updateEnrollmentStatus(Long recruiterUserId, Long enrollmentId, String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!VALID_ENROLL_STATUS.contains(normalized)) {
            throw new BadRequestException("Status must be ACTIVE, PAUSED, REPLIED, or STOPPED");
        }
        OutreachEnrollment enrollment = enrollmentRepository.findByIdAndRecruiterUserId(enrollmentId, recruiterUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrollment not found"));

        enrollment.setStatus(normalized);
        if (!"ACTIVE".equals(normalized)) {
            enrollment.setNextSendAt(null);
        } else if (enrollment.getNextSendAt() == null) {
            enrollment.setNextSendAt(Instant.now());
        }
        OutreachEnrollment saved = enrollmentRepository.save(enrollment);
        int totalSteps = stepRepository.findBySequenceIdOrderByStepOrderAsc(saved.getSequenceId()).size();
        return toEnrollmentDto(saved, totalSteps);
    }

    @Transactional
    public OutreachDispatchResponse dispatchNowForSequence(Long recruiterUserId, Long sequenceId, boolean forceNextStep) {
        OutreachSequence seq = requireOwnedSequence(recruiterUserId, sequenceId);
        if (!"ACTIVE".equals(seq.getStatus())) {
            throw new BadRequestException("Resume the sequence before dispatching emails.");
        }
        List<OutreachEnrollment> active = enrollmentRepository.findBySequenceIdAndStatusOrderByCreatedAtAsc(seq.getId(), "ACTIVE");
        Instant now = Instant.now();
        int sent = 0;
        for (OutreachEnrollment enrollment : active) {
            boolean due = forceNextStep || (enrollment.getNextSendAt() != null && !enrollment.getNextSendAt().isAfter(now));
            if (due && processSingleEnrollment(enrollment, seq)) {
                sent++;
            }
        }
        return new OutreachDispatchResponse(sent);
    }

    @Scheduled(fixedDelayString = "${app.outreach.poll-ms:60000}")
    @Transactional
    public void processDueEnrollments() {
        List<OutreachEnrollment> dueList = enrollmentRepository
                .findByStatusAndNextSendAtLessThanEqualOrderByNextSendAtAsc("ACTIVE", Instant.now());
        if (dueList.isEmpty()) return;

        int sent = 0;
        for (OutreachEnrollment enrollment : dueList) {
            OutreachSequence seq = sequenceRepository.findById(enrollment.getSequenceId()).orElse(null);
            if (seq == null || !"ACTIVE".equals(seq.getStatus())) {
                continue;
            }
            if (processSingleEnrollment(enrollment, seq)) {
                sent++;
            }
        }
        if (sent > 0) {
            log.info("Outreach scheduler dispatched {} due email(s)", sent);
        }
    }

    private boolean processSingleEnrollment(OutreachEnrollment enrollment, OutreachSequence seq) {
        List<OutreachSequenceStep> steps = stepRepository.findBySequenceIdOrderByStepOrderAsc(seq.getId());
        int nextOrder = enrollment.getCurrentStepOrder() + 1;
        OutreachSequenceStep step = steps.stream()
                .filter(s -> s.getStepOrder() == nextOrder)
                .findFirst()
                .orElse(null);

        if (step == null) {
            enrollment.setStatus("COMPLETED");
            enrollment.setNextSendAt(null);
            enrollmentRepository.save(enrollment);
            return false;
        }

        String companyName = companyRepository.findById(seq.getCompanyId())
                .map(Company::getName)
                .orElse("HireSphere Employer");

        String subject = mailerService.interpolate(step.getSubjectTemplate(), enrollment.getCandidateName(), companyName, seq.getJobTitle());
        String body = mailerService.interpolate(step.getBodyTemplate(), enrollment.getCandidateName(), companyName, seq.getJobTitle());

        OutreachDeliveryLog logEntry = new OutreachDeliveryLog();
        logEntry.setEnrollmentId(enrollment.getId());
        logEntry.setSequenceId(seq.getId());
        logEntry.setStepOrder(step.getStepOrder());
        logEntry.setRecipientEmail(enrollment.getCandidateEmail());
        logEntry.setSubject(subject);

        try {
            mailerService.sendOutreachEmail(enrollment.getCandidateEmail(), subject, body, companyName, enrollment.getReplyToken());
            logEntry.setStatus("SENT");
            deliveryLogRepository.save(logEntry);

            Instant now = Instant.now();
            enrollment.setCurrentStepOrder(step.getStepOrder());
            enrollment.setLastSentAt(now);

            OutreachSequenceStep following = steps.stream()
                    .filter(s -> s.getStepOrder() == step.getStepOrder() + 1)
                    .findFirst()
                    .orElse(null);

            if (following == null) {
                enrollment.setStatus("COMPLETED");
                enrollment.setNextSendAt(null);
            } else {
                enrollment.setNextSendAt(now.plus(Math.max(0, following.getDelayDays()), ChronoUnit.DAYS));
            }
            enrollmentRepository.save(enrollment);
            return true;
        } catch (Exception ex) {
            log.warn("Failed sending outreach email for enrollment {}: {}", enrollment.getId(), ex.getMessage());
            logEntry.setStatus("FAILED");
            logEntry.setErrorMessage(ex.getMessage());
            deliveryLogRepository.save(logEntry);
            return false;
        }
    }

    private OutreachSequence requireOwnedSequence(Long recruiterUserId, Long sequenceId) {
        return sequenceRepository.findByIdAndRecruiterUserId(sequenceId, recruiterUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Outreach sequence not found"));
    }

    private OutreachSequenceDto toSequenceDto(OutreachSequence seq) {
        List<OutreachSequenceDto.StepDto> stepDtos = stepRepository
                .findBySequenceIdOrderByStepOrderAsc(seq.getId())
                .stream()
                .map(s -> new OutreachSequenceDto.StepDto(
                        s.getId(), s.getStepOrder(), s.getDelayDays(), s.getSubjectTemplate(), s.getBodyTemplate()
                ))
                .toList();

        List<OutreachEnrollment> enrollments = enrollmentRepository.findBySequenceIdOrderByCreatedAtDesc(seq.getId());
        long activeCount = enrollments.stream().filter(e -> "ACTIVE".equals(e.getStatus())).count();
        long repliedCount = enrollments.stream().filter(e -> "REPLIED".equals(e.getStatus())).count();
        long completedCount = enrollments.stream().filter(e -> "COMPLETED".equals(e.getStatus())).count();
        long sentCount = deliveryLogRepository.countBySequenceIdAndStatus(seq.getId(), "SENT");

        return new OutreachSequenceDto(
                seq.getId(),
                seq.getName(),
                seq.getJobTitle(),
                seq.getStatus(),
                stepDtos,
                enrollments.size(),
                activeCount,
                repliedCount,
                completedCount,
                sentCount,
                seq.getCreatedAt()
        );
    }

    private OutreachEnrollmentDto toEnrollmentDto(OutreachEnrollment e, int totalSteps) {
        return new OutreachEnrollmentDto(
                e.getId(),
                e.getSequenceId(),
                e.getCandidateName(),
                e.getCandidateEmail(),
                e.getCurrentStepOrder(),
                totalSteps,
                e.getStatus(),
                e.getNextSendAt(),
                e.getLastSentAt(),
                e.getReplyMessage(),
                e.getRepliedAt(),
                e.getCreatedAt()
        );
    }
}