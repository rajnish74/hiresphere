package com.hiresphere.reference.dto;

import java.time.Instant;

public record ReferenceCheckDto(
        Long id,
        Long applicationId,
        String refereeName,
        String refereeEmail,
        String relationship,
        String token,
        String status,
        Instant expiresAt,
        Integer technicalRating,
        Integer teamworkRating,
        Integer ownershipRating,
        Integer communicationRating,
        Double overallRating,
        Boolean wouldRehire,
        String strengths,
        String growthAreas,
        Instant submittedAt,
        Instant createdAt
) {
}