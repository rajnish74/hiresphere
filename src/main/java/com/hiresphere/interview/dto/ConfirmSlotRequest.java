package com.hiresphere.interview.dto;

import jakarta.validation.constraints.NotNull;

public record ConfirmSlotRequest(
        @NotNull(message = "slotId is required")
        Long slotId
) {
}