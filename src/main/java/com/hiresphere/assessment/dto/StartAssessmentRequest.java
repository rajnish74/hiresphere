package com.hiresphere.assessment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StartAssessmentRequest(
        @NotBlank(message = "Skill topic is required")
        @Size(max = 80)
        String topic,

        String difficulty
) {
}