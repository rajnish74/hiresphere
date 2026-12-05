package com.hiresphere.screening.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record SubmitScreeningRequest(
        @NotNull Map<Integer, String> answers,
        @Min(0) int tabSwitchCount
) {
}