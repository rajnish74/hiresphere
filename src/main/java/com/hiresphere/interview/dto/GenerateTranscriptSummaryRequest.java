package com.hiresphere.interview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GenerateTranscriptSummaryRequest(
        @NotBlank(message = "Interview transcript cannot be empty")
        @Size(min = 30, max = 30000, message = "Transcript must be between 30 and 30,000 characters")
        String transcript
) {
}