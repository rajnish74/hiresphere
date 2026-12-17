package com.hiresphere.subscription.dto;

import java.time.Instant;

public record SubscriptionEventDto(
        Long id,
        String fromPlan,
        String toPlan,
        String billingCycle,
        int amountInr,
        String note,
        Instant createdAt
) {}