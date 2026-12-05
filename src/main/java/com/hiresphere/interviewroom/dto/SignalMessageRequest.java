package com.hiresphere.interviewroom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignalMessageRequest(
        @NotBlank(message = "Signal type is required")
        @Size(max = 32)
        String type,

        @Size(max = 65000)
        String payload
) {
}