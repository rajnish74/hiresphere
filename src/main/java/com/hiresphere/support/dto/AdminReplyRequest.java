package com.hiresphere.support.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminReplyRequest(
        @NotBlank String status,
        @NotBlank @Size(min = 3, max = 4000) String adminReply
) {}
