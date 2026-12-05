package com.hiresphere.mockinterview.dto;

import jakarta.validation.constraints.Size;

public record StartMockInterviewRequest(
        Long jobId,
        @Size(max = 120) String customRole,
        String difficulty
) {
}