package com.hiresphere.subscription.dto;

import java.util.List;

public record PlanOptionDto(
        String code,
        String displayName,
        String tagline,
        int monthlyPriceInr,
        int yearlyMonthlyPriceInr,
        int maxActiveJobs,
        int maxTeamSeats,
        int maxMonthlyAiCredits,
        List<String> features
) {}