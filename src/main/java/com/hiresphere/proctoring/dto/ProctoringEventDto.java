package com.hiresphere.proctoring.dto;

import java.time.Instant;

public record ProctoringEventDto(
        Long id,
        String eventType,
        String severity,
        String detail,
        Instant occurredAt
) {}