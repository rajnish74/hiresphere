package com.hiresphere.outreach.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EnrollCandidateRequest(
        @NotBlank @Size(max = 120) String candidateName,
        @NotBlank @Email @Size(max = 180) String candidateEmail
) {
}