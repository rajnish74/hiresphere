package com.hiresphere.offer.dto;

import java.util.List;

public record OfferPredictionResponse(
        Long applicationId,
        String candidateName,
        String jobTitle,
        int acceptanceProbability,
        String riskBand,
        double proposedCtcLpa,
        Double expectedSalaryLpa,
        Double jobBandMinLpa,
        Double jobBandMaxLpa,
        String workMode,
        int expiryDays,
        List<FactorBreakdown> factors,
        List<String> closingTips,
        String aiSource
) {
    public record FactorBreakdown(
            String key,
            String label,
            int score,
            int maxScore,
            String status,
            String detail
    ) {
    }
}