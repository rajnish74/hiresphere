package com.hiresphere.interview.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public record ProposeInterviewRequest(
        @NotBlank(message = "Round title is required")
        @Size(max = 120)
        String roundTitle,

        @Size(max = 500)
        String meetingLink,

        @Size(max = 1000)
        String notes,

        @NotEmpty(message = "Provide at least 1 time slot")
        @Size(min = 1, max = 5, message = "Provide between 1 and 5 time slots")
        @Valid
        List<SlotOption> slots
) {
    public record SlotOption(
            @NotNull(message = "Slot start time is required")
            Instant startsAt,
            @NotNull(message = "Slot end time is required")
            Instant endsAt
    ) {
    }
}