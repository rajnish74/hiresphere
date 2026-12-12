package com.hiresphere.referral.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReferralRequest(
        @NotNull Long jobId,
        @NotBlank @Size(max = 100) String candidateName,
        @NotBlank @Email @Size(max = 150) String candidateEmail,
        @Size(max = 500) String note
) {}