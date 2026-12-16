package com.hiresphere.reference.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitReferenceResponseRequest(
        @NotNull @Min(1) @Max(5) Integer technicalRating,
        @NotNull @Min(1) @Max(5) Integer teamworkRating,
        @NotNull @Min(1) @Max(5) Integer ownershipRating,
        @NotNull @Min(1) @Max(5) Integer communicationRating,
        @NotNull Boolean wouldRehire,
        @NotBlank @Size(min = 10, max = 2000) String strengths,
        @Size(max = 2000) String growthAreas
) {
}