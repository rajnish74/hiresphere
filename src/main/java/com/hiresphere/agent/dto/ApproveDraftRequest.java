package com.hiresphere.agent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ApproveDraftRequest(
        @NotNull Long applicationId,
        @NotBlank @Size(max = 200) String subject,
        @NotBlank @Size(min = 10, max = 4000) String body
) {}
