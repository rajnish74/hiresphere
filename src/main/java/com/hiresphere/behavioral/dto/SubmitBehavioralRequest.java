package com.hiresphere.behavioral.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.Map;

public record SubmitBehavioralRequest(
        @NotEmpty Map<Integer, String> answers
) {}