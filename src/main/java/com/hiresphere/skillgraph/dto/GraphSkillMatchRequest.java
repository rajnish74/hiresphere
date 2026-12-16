package com.hiresphere.skillgraph.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record GraphSkillMatchRequest(
        @NotEmpty List<String> candidateSkills,
        @NotEmpty List<String> requiredSkills
) {}