package com.hiresphere.onboarding.dto;

import jakarta.validation.constraints.Size;

public record ReviewTaskRequest(
        boolean approved,
        @Size(max = 500) String reviewNote
) {
}