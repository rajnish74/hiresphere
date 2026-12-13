package com.hiresphere.referral.dto;

import com.hiresphere.referral.entity.Referral;

import java.time.Instant;

public record CompanyReferralDto(
        Long id,
        Long jobId,
        String jobTitle,
        String referrerName,
        String referrerEmail,
        String candidateName,
        String candidateEmail,
        String note,
        String referralCode,
        String status,
        Instant createdAt,
        Instant claimedAt
) {
    public static CompanyReferralDto from(Referral r, String jobTitle, String referrerName, String referrerEmail) {
        return new CompanyReferralDto(
                r.getId(), r.getJobId(), jobTitle, referrerName, referrerEmail,
                r.getCandidateName(), r.getCandidateEmail(), r.getNote(),
                r.getReferralCode(), r.getStatus().name(), r.getCreatedAt(), r.getClaimedAt()
        );
    }
}