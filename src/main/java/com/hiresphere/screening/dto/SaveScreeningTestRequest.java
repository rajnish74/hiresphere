package com.hiresphere.screening.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SaveScreeningTestRequest(
        @NotBlank @Size(max = 120) String title,
        @Min(30) @Max(100) int passCutoffPct,
        @Min(3) @Max(60) int timeLimitMinutes,
        boolean autoShortlist,
        @NotEmpty @Size(min = 1, max = 15) @Valid List<QuestionInput> questions
) {
    public record QuestionInput(
            @NotBlank String questionText,
            @NotBlank String optionA,
            @NotBlank String optionB,
            @NotBlank String optionC,
            @NotBlank String optionD,
            @NotBlank String correctOption
    ) {
    }
}