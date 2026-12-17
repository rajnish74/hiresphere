package com.hiresphere.events;

import java.time.Instant;

public record HiringDomainEvent(
        String eventId,
        String eventType,
        Long tenantId,
        Long actorUserId,
        Long entityId,
        String summary,
        Instant occurredAt
) {}