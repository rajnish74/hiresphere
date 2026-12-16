package com.hiresphere.reference.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateReferenceRequest(
        @NotBlank @Size(max = 120) String refereeName,
        @NotBlank @Email @Size(max = 180) String refereeEmail,
        @NotBlank @Size(max = 80) String relationship
) {
}