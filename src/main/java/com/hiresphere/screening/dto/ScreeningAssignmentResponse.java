package com.hiresphere.screening.dto;

import com.hiresphere.screening.entity.JobScreeningTest;
import com.hiresphere.screening.entity.ScreeningAssignment;

import java.time.Instant;
import java.util.List;

public record ScreeningAssignmentResponse(
        Long assignmentId,
        Long applicationId,
        String testTitle,
        int passCutoffPct,
        int timeLimitMinutes,
        boolean autoShortlist,
        String status,
        Integer scorePct,
        Integer correctCount,
        Integer totalQuestions,
        boolean passed,
        int tabSwitchCount,
        Instant assignedAt,
        Instant completedAt,
        List<ScreeningTestResponse.QuestionDto> questions
) {
    public static ScreeningAssignmentResponse from(ScreeningAssignment a, JobScreeningTest test,
                                                   boolean includeQuestions, boolean includeCorrect) {
        List<ScreeningTestResponse.QuestionDto> qs = includeQuestions
                ? test.getQuestions().stream().map(q -> ScreeningTestResponse.QuestionDto.from(q, includeCorrect)).toList()
                : List.of();
        return new ScreeningAssignmentResponse(
                a.getId(), a.getApplicationId(), test.getTitle(), test.getPassCutoffPct(),
                test.getTimeLimitMinutes(), test.isAutoShortlist(), a.getStatus(),
                a.getScorePct(), a.getCorrectCount(), a.getTotalQuestions(),
                a.isPassed(), a.getTabSwitchCount(), a.getAssignedAt(), a.getCompletedAt(), qs
        );
    }
}