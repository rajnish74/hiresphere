package com.hiresphere.reference.dto;

import java.time.Instant;

public record PublicReferenceFormDto(
        String candidateName,
        String jobTitle,
        String companyName,
        String refereeName,
        String relationship,
        String status,
        Instant expiresAt,
        Instant submittedAt
) {
}