package com.hiresphere.onboarding.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record UpdatePlanRequest(
        LocalDate startDate,
        @Size(max = 1000) String welcomeNote
) {
}