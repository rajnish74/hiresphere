package com.hiresphere.referral.dto;

public record ClaimResultDto(
        Long jobId,
        String jobTitle,
        String companyName,
        String referralCode
) {}