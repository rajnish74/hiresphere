package com.hiresphere.referral.dto;

import java.util.List;

public record ReferralDashboardDto(
        long total,
        long invited,
        long claimed,
        long hired,
        List<ReferralItemDto> items
) {}