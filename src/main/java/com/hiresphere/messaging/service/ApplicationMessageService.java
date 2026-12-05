package com.hiresphere.messaging.service;

import com.hiresphere.application.dto.ApplicationDetailResponse;
import com.hiresphere.application.dto.RecruiterApplicationResponse;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.service.JobApplicationService;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.messaging.dto.ApplicationMessageResponse;
import com.hiresphere.messaging.dto.MessageThreadResponse;
import com.hiresphere.messaging.entity.ApplicationMessage;
import com.hiresphere.messaging.repository.ApplicationMessageRepository;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.notification.stream.NotificationStreamHub;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ApplicationMessageService {

    private static final Set<ApplicationStatus> ACTIVE_CHAT_STATUSES = Set.of(
            ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.OFFER
    );

    private final ApplicationMessageRepository messageRepository;
    private final JobApplicationService applicationService;
    private final JobQueryService jobQueryService;
    private final CompanyService companyService;
    private final UserService userService;
    private final NotificationStreamHub streamHub;
    private final InAppNotificationService notificationService;

    @Transactional
    public MessageThreadResponse getThread(Long userId, String role, Long applicationId) {
        AccessContext access = verifyAccess(userId, role, applicationId);
        messageRepository.markOthersRead(applicationId, userId, Instant.now());

        List<ApplicationMessageResponse> items = messageRepository
                .findByApplicationIdOrderByCreatedAtAsc(applicationId)
                .stream()
                .map(m -> ApplicationMessageResponse.from(m, userId))
                .toList();

        boolean canSend = ACTIVE_CHAT_STATUSES.contains(access.status());
        String lockReason = canSend ? null : lockReasonFor(access.status());
        return new MessageThreadResponse(applicationId, canSend, lockReason, items);
    }

    @Transactional
    public ApplicationMessageResponse send(Long userId, String role, Long applicationId, String rawBody) {
        AccessContext access = verifyAccess(userId, role, applicationId);
        if (!ACTIVE_CHAT_STATUSES.contains(access.status())) {
            throw new BadRequestException(lockReasonFor(access.status()));
        }

        String senderName = userService.getById(userId).fullName();
        String trimmed = rawBody.trim();

        ApplicationMessage msg = new ApplicationMessage();
        msg.setApplicationId(applicationId);
        msg.setSenderUserId(userId);
        msg.setSenderRole(role);
        msg.setSenderName(senderName);
        msg.setBody(trimmed);

        ApplicationMessage saved = messageRepository.save(msg);

        if (access.otherPartyUserId() != null) {
            String preview = trimmed.length() > 120 ? trimmed.substring(0, 117) + "..." : trimmed;
            notificationService.create(
                    access.otherPartyUserId(),
                    NotificationType.APPLICATION_STATUS_CHANGED,
                    "New message from " + senderName,
                    access.jobTitle(),
                    preview,
                    NotificationTarget.APPLICATION,
                    applicationId
            );
            streamHub.nudge(access.otherPartyUserId());
        }
        return ApplicationMessageResponse.from(saved, userId);
    }

    private AccessContext verifyAccess(Long userId, String role, Long applicationId) {
        if ("RECRUITER".equals(role)) {
            RecruiterApplicationResponse app = applicationService.getForRecruiter(userId, applicationId);
            return new AccessContext(app.status(), app.candidateUserId(), app.jobTitle());
        }
        ApplicationDetailResponse app = applicationService.getMine(userId, applicationId);
        Long recruiterUserId = jobQueryService.findCompanyId(app.jobId())
                .flatMap(companyService::getOwnerId)
                .orElse(null);
        return new AccessContext(app.status(), recruiterUserId, app.jobTitle());
    }

    private static String lockReasonFor(ApplicationStatus status) {
        if (status == ApplicationStatus.APPLIED) {
            return "Direct messaging unlocks once the application is shortlisted.";
        }
        return "This application is closed. Past messages remain visible as read-only.";
    }

    private record AccessContext(ApplicationStatus status, Long otherPartyUserId, String jobTitle) {
    }
}