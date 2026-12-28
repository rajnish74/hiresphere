package com.hiresphere.support.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTicketRequest(
        @NotBlank @Size(max = 40) String category,
        String priority,
        @NotBlank @Size(min = 4, max = 200) String subject,
        @NotBlank @Size(min = 10, max = 4000) String description
) {}
