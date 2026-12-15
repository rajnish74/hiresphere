package com.hiresphere.brand.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AiCareerPageDraftDto(
        String tagline,
        String cultureSummary,
        List<String> perks,
        List<String> techStack,
        List<String> hiringSteps
) {
}