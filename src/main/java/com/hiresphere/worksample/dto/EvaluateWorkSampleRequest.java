package com.hiresphere.worksample.dto;

import jakarta.validation.constraints.*;

public record EvaluateWorkSampleRequest(
        @Min(1) @Max(5) int codeQualityScore,
        @Min(1) @Max(5) int architectureScore,
        @Min(1) @Max(5) int correctnessScore,
        @Min(1) @Max(5) int documentationScore,
        @NotBlank @Size(min = 5, max = 3000) String reviewerFeedback
) {}