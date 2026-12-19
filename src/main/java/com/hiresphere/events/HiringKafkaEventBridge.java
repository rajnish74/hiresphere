package com.hiresphere.events;

import com.hiresphere.application.event.ApplicationStatusChangedEvent;
import com.hiresphere.application.event.ApplicationSubmittedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class HiringKafkaEventBridge {

    private final HiringEventPublisher publisher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        publisher.publish(
                "APPLICATION_SUBMITTED",
                event.companyId(),
                event.candidateUserId(),
                event.applicationId(),
                event.candidateName() + " applied for " + event.jobTitle()
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApplicationStatusChanged(ApplicationStatusChangedEvent event) {
        publisher.publish(
                "APPLICATION_STATUS_CHANGED",
                event.companyId(),
                event.candidateUserId(),
                event.applicationId(),
                event.candidateName() + " moved " + event.from() + " -> " + event.to() + " (" + event.jobTitle() + ")"
        );
    }
}