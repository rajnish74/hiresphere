package com.hiresphere.interview.dto;

import java.util.List;

public record InterviewKitResponse(
        Long applicationId,
        String jobTitle,
        List<String> matchedSkills,
        List<String> missingSkills,
        String focusSummary,
        List<InterviewQuestion> questions,
        String source,
        boolean cached,
        String degradedReason
) {
    public record InterviewQuestion(
            String skill,
            String category,
            String difficulty,
            String question,
            String whatToLookFor
    ) {
    }
}