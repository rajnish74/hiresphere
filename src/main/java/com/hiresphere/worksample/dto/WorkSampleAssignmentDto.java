package com.hiresphere.worksample.dto;

import com.hiresphere.worksample.entity.WorkSampleAssignment;

import java.time.Instant;

public record WorkSampleAssignmentDto(
        Long id,
        Long applicationId,
        Long jobId,
        String title,
        String brief,
        String techStack,
        String starterRepoUrl,
        Instant dueAt,
        String status,
        String repoUrl,
        String liveDemoUrl,
        String submissionNotes,
        Instant submittedAt,
        Integer codeQualityScore,
        Integer architectureScore,
        Integer correctnessScore,
        Integer documentationScore,
        Integer overallScorePct,
        String reviewerFeedback,
        Instant evaluatedAt,
        Instant createdAt
) {
    public static WorkSampleAssignmentDto from(WorkSampleAssignment w) {
        return new WorkSampleAssignmentDto(
                w.getId(), w.getApplicationId(), w.getJobId(),
                w.getTitle(), w.getBrief(), w.getTechStack(), w.getStarterRepoUrl(),
                w.getDueAt(), w.getStatus(),
                w.getRepoUrl(), w.getLiveDemoUrl(), w.getSubmissionNotes(), w.getSubmittedAt(),
                w.getCodeQualityScore(), w.getArchitectureScore(),
                w.getCorrectnessScore(), w.getDocumentationScore(),
                w.getOverallScorePct(), w.getReviewerFeedback(), w.getEvaluatedAt(),
                w.getCreatedAt()
        );
    }
}