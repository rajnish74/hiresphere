package com.hiresphere.events;

import com.hiresphere.outbox.OutboxEvent;
import com.hiresphere.outbox.OutboxEventHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class HiringOutboxEventHandler implements OutboxEventHandler {

    private final HiringEventPublisher publisher;
    private final JsonMapper jsonMapper;

    @Override
    public boolean supports(String eventType) {
        return HiringKafkaEventBridge.EVENT_APPLICATION_SUBMITTED.equals(eventType)
                || HiringKafkaEventBridge.EVENT_APPLICATION_STATUS_CHANGED.equals(eventType);
    }

    @Override
    public void handle(OutboxEvent event) {
        HiringOutboxPayload payload = jsonMapper.readValue(event.getPayload(), HiringOutboxPayload.class);
        publisher.publish(
                payload.eventType(),
                payload.companyId(),
                payload.candidateUserId(),
                payload.applicationId(),
                payload.summary()
        );
    }
}
