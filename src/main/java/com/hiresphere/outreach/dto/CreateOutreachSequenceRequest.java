package com.hiresphere.outreach.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateOutreachSequenceRequest(
        @NotBlank @Size(max = 150) String name,
        @NotBlank @Size(max = 150) String jobTitle,
        @NotEmpty @Size(max = 6) List<@Valid StepInput> steps
) {
    public record StepInput(
            @Min(0) @Max(30) int delayDays,
            @NotBlank @Size(max = 250) String subjectTemplate,
            @NotBlank @Size(max = 5000) String bodyTemplate
    ) {
    }
}