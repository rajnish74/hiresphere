package com.hiresphere.behavioral.dto;

import java.util.List;

public record BehavioralScenarioDto(
        int id,
        String theme,
        String prompt,
        List<OptionDto> options
) {
    public record OptionDto(String key, String text) {}
}