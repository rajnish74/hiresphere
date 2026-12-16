package com.hiresphere.behavioral.dto;

import com.hiresphere.behavioral.entity.BehavioralAssessment;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

public record BehavioralAssessmentDto(
        Long id,
        Long applicationId,
        String status,
        Integer ownershipScore,
        Integer collaborationScore,
        Integer adaptabilityScore,
        Integer communicationScore,
        Integer executionScore,
        Integer overallFitScore,
        String archetype,
        String summary,
        List<String> probeQuestions,
        Instant assignedAt,
        Instant completedAt,
        List<BehavioralScenarioDto> scenarios
) {
    public static BehavioralAssessmentDto from(BehavioralAssessment b, List<BehavioralScenarioDto> scenarios) {
        List<String> probes = (b.getProbeQuestions() == null || b.getProbeQuestions().isBlank())
                ? List.of()
                : Arrays.stream(b.getProbeQuestions().split("\\|\\|"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return new BehavioralAssessmentDto(
                b.getId(),
                b.getApplicationId(),
                b.getStatus(),
                b.getOwnershipScore(),
                b.getCollaborationScore(),
                b.getAdaptabilityScore(),
                b.getCommunicationScore(),
                b.getExecutionScore(),
                b.getOverallFitScore(),
                b.getArchetype(),
                b.getSummary(),
                probes,
                b.getAssignedAt(),
                b.getCompletedAt(),
                scenarios
        );
    }
}