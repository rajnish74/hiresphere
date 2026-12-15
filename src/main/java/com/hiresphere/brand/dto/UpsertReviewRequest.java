package com.hiresphere.brand.dto;

import jakarta.validation.constraints.*;

public record UpsertReviewRequest(
        boolean anonymous,
        @Size(max = 120) String roleTitle,
        @Min(1) @Max(5) int overallRating,
        @Min(1) @Max(5) int interviewRating,
        @Min(1) @Max(5) int cultureRating,
        @Min(1) @Max(5) int compensationRating,
        boolean recommendsCompany,
        @NotBlank @Size(min = 5, max = 160) String headline,
        @NotBlank @Size(min = 10, max = 2000) String pros,
        @NotBlank @Size(min = 10, max = 2000) String cons
) {
}