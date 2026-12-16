package com.hiresphere.worksample.dto;

import jakarta.validation.constraints.*;

public record AssignWorkSampleRequest(
        @NotBlank @Size(max = 160) String title,
        @NotBlank @Size(min = 20, max = 6000) String brief,
        @Size(max = 240) String techStack,
        @Size(max = 500) String starterRepoUrl,
        @Min(1) @Max(14) int dueInDays
) {}