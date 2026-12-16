package com.hiresphere.outreach.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OutreachAiDraftRequest(
        @NotBlank @Size(max = 150) String jobTitle,
        @Size(max = 400) String pitchNotes
) {
}