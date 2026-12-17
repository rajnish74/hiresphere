package com.hiresphere.subscription.dto;

import java.time.Instant;
import java.util.List;

public record SubscriptionOverviewDto(
        Long companyId,
        String companyName,
        String planCode,
        String planName,
        String status,
        String billingCycle,
        int priceInr,
        boolean testMode,
        int maxActiveJobs,
        int maxTeamSeats,
        int maxMonthlyAiCredits,
        int activeJobsUsed,
        int totalApplicationsCount,
        int interviewsScheduledCount,
        Instant renewsAt,
        Instant updatedAt,
        List<PlanOptionDto> plans,
        List<SubscriptionEventDto> history
) {}