package com.hiresphere.proctoring.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecordTelemetryRequest(
        @NotBlank @Size(max = 32) String eventType,
        @Size(max = 400) String detail,
        @Size(max = 20000) String submissionFingerprint
) {}