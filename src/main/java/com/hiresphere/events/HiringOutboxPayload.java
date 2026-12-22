package com.hiresphere.events;

public record HiringOutboxPayload(
        String eventType,
        Long companyId,
        Long candidateUserId,
        Long applicationId,
        String summary
) {}
