package com.hiresphere.events;

import com.hiresphere.application.event.ApplicationStatusChangedEvent;
import com.hiresphere.application.event.ApplicationSubmittedEvent;
import com.hiresphere.outbox.OutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class HiringKafkaEventBridge {

    public static final String EVENT_APPLICATION_SUBMITTED = "APPLICATION_SUBMITTED";
    public static final String EVENT_APPLICATION_STATUS_CHANGED = "APPLICATION_STATUS_CHANGED";

    private final OutboxService outboxService;

    /**
     * Runs BEFORE_COMMIT inside the caller's DB transaction so domain state
     * and outbox_events commit atomically (zero dual-write loss).
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        String summary = event.candidateName() + " applied for " + event.jobTitle();
        outboxService.enqueue(
                "APPLICATION",
                String.valueOf(event.applicationId()),
                EVENT_APPLICATION_SUBMITTED,
                new HiringOutboxPayload(
                        EVENT_APPLICATION_SUBMITTED,
                        event.companyId(),
                        event.candidateUserId(),
                        event.applicationId(),
                        summary
                )
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onApplicationStatusChanged(ApplicationStatusChangedEvent event) {
        String summary = event.candidateName() + " moved " + event.from() + " -> " + event.to() + " (" + event.jobTitle() + ")";
        outboxService.enqueue(
                "APPLICATION",
                String.valueOf(event.applicationId()),
                EVENT_APPLICATION_STATUS_CHANGED,
                new HiringOutboxPayload(
                        EVENT_APPLICATION_STATUS_CHANGED,
                        event.companyId(),
                        event.candidateUserId(),
                        event.applicationId(),
                        summary
                )
        );
    }
}
