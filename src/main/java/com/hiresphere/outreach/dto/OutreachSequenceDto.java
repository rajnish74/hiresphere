package com.hiresphere.outreach.dto;

import java.time.Instant;
import java.util.List;

public record OutreachSequenceDto(
        Long id,
        String name,
        String jobTitle,
        String status,
        List<StepDto> steps,
        long enrolledCount,
        long activeCount,
        long repliedCount,
        long completedCount,
        long emailsSentCount,
        Instant createdAt
) {
    public record StepDto(
            Long id,
            int stepOrder,
            int delayDays,
            String subjectTemplate,
            String bodyTemplate
    ) {
    }
}