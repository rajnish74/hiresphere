package com.hiresphere.brand.dto;

public record ReviewSummaryDto(
        long totalReviews,
        double averageOverall,
        double averageInterview,
        double averageCulture,
        double averageCompensation,
        int recommendPercent
) {
}