package com.hiresphere.outbox;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelayWorker {

    private static final long BASE_BACKOFF_SECONDS = 15L;
    private static final long MAX_BACKOFF_SECONDS = 900L; // 15 minutes

    private final OutboxEventRepository repository;
    private final List<OutboxEventHandler> handlers;
    private final MeterRegistry meterRegistry;

    @Value("${app.outbox.batch-size:25}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${app.outbox.poll-delay-ms:15000}")
    @Transactional
    public void relayDueEvents() {
        List<OutboxEvent> batch = repository.lockDueEvents(Instant.now(), batchSize);
        if (batch.isEmpty()) {
            return;
        }

        for (OutboxEvent event : batch) {
            processSingle(event);
        }
        repository.saveAll(batch);
    }

    private void processSingle(OutboxEvent event) {
        try {
            List<OutboxEventHandler> matching = handlers.stream()
                    .filter(h -> h.supports(event.getEventType()))
                    .toList();

            for (OutboxEventHandler handler : matching) {
                handler.handle(event);
            }

            event.setStatus(OutboxStatus.PROCESSED);
            event.setProcessedAt(Instant.now());
            event.setLastError(null);
            meterRegistry.counter("hiresphere.outbox.processed", "eventType", event.getEventType()).increment();
        } catch (Exception ex) {
            int nextRetry = event.getRetryCount() + 1;
            event.setRetryCount(nextRetry);
            event.setLastError(truncate(ex.getClass().getSimpleName() + ": " + ex.getMessage(), 1000));

            if (nextRetry >= event.getMaxRetries()) {
                event.setStatus(OutboxStatus.DEAD);
                meterRegistry.counter("hiresphere.outbox.dead", "eventType", event.getEventType()).increment();
                log.error("Outbox event {} ({}) moved to DLQ after {} attempts: {}",
                        event.getId(), event.getEventType(), nextRetry, ex.getMessage());
            } else {
                long delaySeconds = Math.min(MAX_BACKOFF_SECONDS, BASE_BACKOFF_SECONDS * (1L << (nextRetry - 1)));
                event.setNextAttemptAt(Instant.now().plusSeconds(delaySeconds));
                meterRegistry.counter("hiresphere.outbox.retried", "eventType", event.getEventType()).increment();
                log.warn("Outbox event {} ({}) failed (attempt {}/{}), retrying in {}s: {}",
                        event.getId(), event.getEventType(), nextRetry, event.getMaxRetries(), delaySeconds, ex.getMessage());
            }
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
