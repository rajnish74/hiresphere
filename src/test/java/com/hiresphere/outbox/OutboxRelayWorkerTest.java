package com.hiresphere.outbox;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxRelayWorkerTest {

    @Mock
    private OutboxEventRepository repository;

    @Mock
    private OutboxEventHandler handler;

    private SimpleMeterRegistry meterRegistry;
    private OutboxRelayWorker worker;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        worker = new OutboxRelayWorker(repository, List.of(handler), meterRegistry);
        ReflectionTestUtils.setField(worker, "batchSize", 25);
    }

    @Test
    void shouldMarkEventProcessedWhenHandlerSucceeds() throws Exception {
        OutboxEvent event = OutboxEvent.pending("APPLICATION", "42", "APPLICATION_SUBMITTED", "{}");
        when(repository.lockDueEvents(any(Instant.class), eq(25))).thenReturn(List.of(event));
        when(handler.supports("APPLICATION_SUBMITTED")).thenReturn(true);

        worker.relayDueEvents();

        verify(handler).handle(event);
        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PROCESSED);
        assertThat(event.getProcessedAt()).isNotNull();
        assertThat(event.getLastError()).isNull();
        assertThat(meterRegistry.counter("hiresphere.outbox.processed", "eventType", "APPLICATION_SUBMITTED").count())
                .isEqualTo(1.0);
    }

    @Test
    void shouldScheduleExponentialBackoffOnTransientFailure() throws Exception {
        OutboxEvent event = OutboxEvent.pending("APPLICATION", "43", "APPLICATION_SUBMITTED", "{}");
        event.setMaxRetries(5);
        Instant before = Instant.now();

        when(repository.lockDueEvents(any(Instant.class), eq(25))).thenReturn(List.of(event));
        when(handler.supports("APPLICATION_SUBMITTED")).thenReturn(true);
        doThrow(new RuntimeException("Kafka broker unavailable")).when(handler).handle(event);

        worker.relayDueEvents();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(event.getRetryCount()).isEqualTo(1);
        assertThat(event.getNextAttemptAt()).isAfter(before.plusSeconds(10));
        assertThat(event.getLastError()).contains("Kafka broker unavailable");
    }

    @Test
    void shouldMoveEventToDeadLetterQueueWhenMaxRetriesReached() throws Exception {
        OutboxEvent event = OutboxEvent.pending("APPLICATION", "44", "APPLICATION_STATUS_CHANGED", "{}");
        event.setMaxRetries(3);
        event.setRetryCount(2);

        when(repository.lockDueEvents(any(Instant.class), eq(25))).thenReturn(List.of(event));
        when(handler.supports("APPLICATION_STATUS_CHANGED")).thenReturn(true);
        doThrow(new IllegalStateException("Persistent serialization error")).when(handler).handle(event);

        worker.relayDueEvents();

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.DEAD);
        assertThat(event.getRetryCount()).isEqualTo(3);
        assertThat(event.getLastError()).contains("Persistent serialization error");
        assertThat(meterRegistry.counter("hiresphere.outbox.dead", "eventType", "APPLICATION_STATUS_CHANGED").count())
                .isEqualTo(1.0);
    }
}
