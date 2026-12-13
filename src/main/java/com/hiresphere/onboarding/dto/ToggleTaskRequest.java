package com.hiresphere.onboarding.dto;

import jakarta.validation.constraints.Size;

public record ToggleTaskRequest(
        boolean completed,
        @Size(max = 500) String completionNote
) {
}