package com.hiresphere.assessment.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record SubmitAssessmentRequest(
        @NotNull
        Map<Integer, String> answers
) {
}