package com.hiresphere.referral.dto;

import com.hiresphere.referral.entity.Referral;

import java.time.Instant;

public record ReferralItemDto(
        Long id,
        Long jobId,
        String jobTitle,
        String companyName,
        String candidateName,
        String candidateEmail,
        String note,
        String referralCode,
        String status,
        Instant createdAt,
        Instant claimedAt
) {
    public static ReferralItemDto from(Referral r, String jobTitle, String companyName) {
        return new ReferralItemDto(
                r.getId(), r.getJobId(), jobTitle, companyName,
                r.getCandidateName(), r.getCandidateEmail(), r.getNote(),
                r.getReferralCode(), r.getStatus().name(), r.getCreatedAt(), r.getClaimedAt()
        );
    }
}