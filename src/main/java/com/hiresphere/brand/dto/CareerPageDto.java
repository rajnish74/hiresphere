package com.hiresphere.brand.dto;

import java.time.Instant;
import java.util.List;

public record CareerPageDto(
        Long id,
        Long companyId,
        String companyName,
        String industry,
        String location,
        String website,
        boolean verified,
        String slug,
        String tagline,
        String accentColor,
        String cultureSummary,
        List<String> perks,
        List<String> techStack,
        List<String> hiringSteps,
        boolean published,
        Instant updatedAt
) {
}