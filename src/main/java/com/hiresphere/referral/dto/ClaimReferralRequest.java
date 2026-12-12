package com.hiresphere.referral.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClaimReferralRequest(
        @NotBlank @Size(max = 24) String referralCode
) {}