package com.hiresphere.mockinterview.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitMockAnswerRequest(
        @NotBlank(message = "Answer cannot be empty")
        @Size(max = 4000, message = "Answer can be at most 4000 characters")
        String answer
) {
}