package com.hiresphere.outbox;

import com.hiresphere.common.dto.PageResponse;
import com.hiresphere.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository repository;
    private final JsonMapper jsonMapper;

    public record OutboxEventDto(
            Long id,
            String aggregateType,
            String aggregateId,
            String eventType,
            OutboxStatus status,
            int retryCount,
            int maxRetries,
            Instant nextAttemptAt,
            String lastError,
            Instant createdAt,
            Instant processedAt
    ) {
        static OutboxEventDto from(OutboxEvent e) {
            return new OutboxEventDto(
                    e.getId(), e.getAggregateType(), e.getAggregateId(), e.getEventType(),
                    e.getStatus(), e.getRetryCount(), e.getMaxRetries(),
                    e.getNextAttemptAt(), e.getLastError(), e.getCreatedAt(), e.getProcessedAt()
            );
        }
    }

    public record OutboxStats(long pending, long processed, long dead) {}

    /**
     * Persists an event inside the caller's active database transaction so
     * domain state and event intent commit atomically (eliminates dual-write).
     */
    @Transactional
    public OutboxEvent enqueue(String aggregateType, String aggregateId, String eventType, Object payload) {
        String json = (payload instanceof String s) ? s : jsonMapper.writeValueAsString(payload);
        return repository.save(OutboxEvent.pending(aggregateType, aggregateId, eventType, json));
    }

    @Transactional(readOnly = true)
    public PageResponse<OutboxEventDto> list(OutboxStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<OutboxEvent> result = (status == null)
                ? repository.findAllByOrderByCreatedAtDesc(pageable)
                : repository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return PageResponse.of(result, OutboxEventDto::from);
    }

    @Transactional(readOnly = true)
    public OutboxStats stats() {
        return new OutboxStats(
                repository.countByStatus(OutboxStatus.PENDING),
                repository.countByStatus(OutboxStatus.PROCESSED),
                repository.countByStatus(OutboxStatus.DEAD)
        );
    }

    @Transactional
    public OutboxEventDto replay(Long id) {
        OutboxEvent event = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Outbox event not found: " + id));
        event.setStatus(OutboxStatus.PENDING);
        event.setRetryCount(0);
        event.setNextAttemptAt(Instant.now());
        event.setLastError(null);
        event.setProcessedAt(null);
        return OutboxEventDto.from(repository.save(event));
    }

    @Transactional
    public int replayAllDead() {
        List<OutboxEvent> deadEvents = repository.findByStatus(OutboxStatus.DEAD);
        Instant now = Instant.now();
        for (OutboxEvent event : deadEvents) {
            event.setStatus(OutboxStatus.PENDING);
            event.setRetryCount(0);
            event.setNextAttemptAt(now);
            event.setLastError(null);
            event.setProcessedAt(null);
        }
        repository.saveAll(deadEvents);
        return deadEvents.size();
    }
}
