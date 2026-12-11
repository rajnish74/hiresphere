package com.hiresphere.webhook;

import com.hiresphere.application.event.ApplicationStatusChangedEvent;
import com.hiresphere.application.event.ApplicationSubmittedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class WebhookEventListener {

    private final WebhookDispatcher dispatcher;

    // fire only after DB commit so rolled-back transactions never send ghost webhooks
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApplicationSubmitted(ApplicationSubmittedEvent e) {
        dispatcher.dispatch(e.companyId(), WebhookEventType.APPLICATION_SUBMITTED, Map.of(
                "applicationId", e.applicationId(),
                "candidateName", e.candidateName(),
                "jobTitle", e.jobTitle(),
                "companyName", e.companyName()
        ));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onApplicationStatusChanged(ApplicationStatusChangedEvent e) {
        dispatcher.dispatch(e.companyId(), WebhookEventType.APPLICATION_STAGE_CHANGED, Map.of(
                "applicationId", e.applicationId(),
                "candidateName", e.candidateName(),
                "jobTitle", e.jobTitle(),
                "fromStage", e.from().name(),
                "toStage", e.to().name()
        ));
    }
}