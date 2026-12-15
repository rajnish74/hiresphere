package com.hiresphere.brand.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateCareerPageRequest(
        @NotBlank @Size(min = 3, max = 80) String slug,
        @Size(max = 220) String tagline,
        @NotBlank @Size(max = 24) String accentColor,
        @Size(max = 4000) String cultureSummary,
        @Size(max = 15) List<@NotBlank @Size(max = 80) String> perks,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> techStack,
        @Size(max = 8) List<@NotBlank @Size(max = 120) String> hiringSteps,
        boolean published
) {
}