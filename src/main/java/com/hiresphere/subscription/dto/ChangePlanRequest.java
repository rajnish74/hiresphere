package com.hiresphere.subscription.dto;

import jakarta.validation.constraints.NotBlank;

public record ChangePlanRequest(
        @NotBlank String planCode,
        @NotBlank String billingCycle
) {}