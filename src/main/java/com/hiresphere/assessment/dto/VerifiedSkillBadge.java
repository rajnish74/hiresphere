package com.hiresphere.assessment.dto;

import java.time.Instant;

public record VerifiedSkillBadge(
        String skillTopic,
        int bestScorePct,
        String difficulty,
        Instant verifiedAt
) {
}