package com.hiresphere.events;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
public class HiringEventPublisher {

    private final ObjectProvider<KafkaTemplate<String, String>> kafkaProvider;
    private final JsonMapper jsonMapper;
    private final Counter publishedCounter;
    private final boolean enabled;
    private final String topic;

    public HiringEventPublisher(
            ObjectProvider<KafkaTemplate<String, String>> kafkaProvider,
            JsonMapper jsonMapper,
            MeterRegistry registry,
            @Value("${app.kafka.enabled:false}") boolean enabled,
            @Value("${app.kafka.topic:hiresphere.hiring.events}") String topic) {
        this.kafkaProvider = kafkaProvider;
        this.jsonMapper = jsonMapper;
        this.enabled = enabled;
        this.topic = topic;
        this.publishedCounter = Counter.builder("hiresphere_kafka_events_published_total")
                .description("Hiring domain events published to Apache Kafka")
                .register(registry);
    }

    public HiringDomainEvent publish(String eventType, Long tenantId, Long actorUserId, Long entityId, String summary) {
        HiringDomainEvent event = new HiringDomainEvent(
                UUID.randomUUID().toString(),
                eventType,
                tenantId,
                actorUserId,
                entityId,
                summary,
                Instant.now()
        );

        if (!enabled) {
            log.debug("[KAFKA_DISABLED] Skipping publish of {}", eventType);
            return event;
        }

        KafkaTemplate<String, String> template = kafkaProvider.getIfAvailable();
        if (template == null) {
            return event;
        }

        try {
            // Partition key = tenantId so every company's events preserve strict ordering
            String partitionKey = tenantId != null ? "tenant-" + tenantId : "global";
            String payload = jsonMapper.writeValueAsString(event);
            template.send(topic, partitionKey, payload);
            publishedCounter.increment();
            log.info("[KAFKA_PRODUCED] topic={} key={} type={} id={}", topic, partitionKey, eventType, event.eventId());
        } catch (Exception e) {
            log.warn("[KAFKA_PUBLISH_FAILED] type={} err={}", eventType, e.getMessage());
        }
        return event;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String topic() {
        return topic;
    }
}