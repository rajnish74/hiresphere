package com.hiresphere.interview.dto;

import java.util.List;

public record InterviewPrepResponse(
        Long applicationId,
        String jobTitle,
        String companyName,
        List<String> matchedSkills,
        List<String> missingSkills,
        String overview,
        List<String> focusTopics,
        List<PracticeQuestion> practiceQuestions,
        String studyTip,
        String source,
        boolean cached,
        String degradedReason
) {
    public record PracticeQuestion(
            String topic,
            String question,
            String prepHint
    ) {
    }
}