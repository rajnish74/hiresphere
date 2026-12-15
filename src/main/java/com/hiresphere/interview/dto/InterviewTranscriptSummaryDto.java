package com.hiresphere.interview.dto;

import java.time.Instant;
import java.util.List;

public record InterviewTranscriptSummaryDto(
        Long id,
        Long interviewId,
        String candidateName,
        String jobTitle,
        String roundTitle,
        String rawTranscript,
        String executiveSummary,
        String recommendation,
        int overallScore,
        int technicalScore,
        int communicationScore,
        int problemSolvingScore,
        List<String> strengths,
        List<String> concerns,
        List<String> topicsCovered,
        List<String> followUpQuestions,
        String source,
        Instant updatedAt
) {
}