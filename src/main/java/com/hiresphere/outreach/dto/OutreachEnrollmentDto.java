package com.hiresphere.outreach.dto;

import java.time.Instant;

public record OutreachEnrollmentDto(
        Long id,
        Long sequenceId,
        String candidateName,
        String candidateEmail,
        int currentStepOrder,
        int totalSteps,
        String status,
        Instant nextSendAt,
        Instant lastSentAt,
        String replyMessage,
        Instant repliedAt,
        Instant createdAt
) {
}
