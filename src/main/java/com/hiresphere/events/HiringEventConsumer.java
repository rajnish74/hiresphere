package com.hiresphere.events;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class HiringEventConsumer {

    private static final int MAX_RECENT = 20;

    private final JsonMapper jsonMapper;
    private final MeterRegistry registry;
    private final Counter consumedCounter;
    private final Deque<HiringDomainEvent> recentEvents = new ConcurrentLinkedDeque<>();

    public HiringEventConsumer(JsonMapper jsonMapper, MeterRegistry registry) {
        this.jsonMapper = jsonMapper;
        this.registry = registry;
        this.consumedCounter = Counter.builder("hiresphere_kafka_events_consumed_total")
                .description("Hiring domain events consumed from Apache Kafka")
                .register(registry);
    }

    @KafkaListener(topics = "${app.kafka.topic:hiresphere.hiring.events}", groupId = "hiresphere-core-group")
    public void onEvent(String payload) {
        try {
            HiringDomainEvent event = jsonMapper.readValue(payload, HiringDomainEvent.class);
            consumedCounter.increment();
            Counter.builder("hiresphere_kafka_events_by_type_total")
                    .tag("eventType", event.eventType() != null ? event.eventType() : "UNKNOWN")
                    .register(registry)
                    .increment();
            recentEvents.addFirst(event);
            while (recentEvents.size() > MAX_RECENT) {
                recentEvents.pollLast();
            }
            log.info("[KAFKA_CONSUMED] type={} tenantId={} entityId={} summary={}",
                    event.eventType(), event.tenantId(), event.entityId(), event.summary());
        } catch (Exception e) {
            log.warn("[KAFKA_CONSUME_ERROR] {}", e.getMessage());
        }
    }

    public List<HiringDomainEvent> recent() {
        return new ArrayList<>(recentEvents);
    }
}