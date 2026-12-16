package com.hiresphere.offer.dto;

public record OfferPredictionRequest(
        Double proposedCtcLpa,
        String workMode,
        Integer expiryDays,
        Boolean includeAiPlaybook
) {
}