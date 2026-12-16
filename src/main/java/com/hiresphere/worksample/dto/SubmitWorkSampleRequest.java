package com.hiresphere.worksample.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitWorkSampleRequest(
        @NotBlank @Size(max = 500) String repoUrl,
        @Size(max = 500) String liveDemoUrl,
        @NotBlank @Size(min = 10, max = 4000) String submissionNotes
) {}