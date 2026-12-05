package com.hiresphere.resumescan.dto;

import java.util.List;

public record ResumeAtsScanResponse(
        String fileName,
        int pages,
        int wordCount,
        int atsScore,
        String grade,
        List<PillarScore> pillars,
        List<String> matchedKeywords,
        List<String> missingKeywords,
        String targetJobTitle,
        String summary,
        List<String> strengths,
        List<String> criticalIssues,
        List<RewriteSuggestion> rewriteSuggestions,
        int redactedPiiCount,
        String source,
        boolean cached,
        String degradedReason
) {
    public record PillarScore(String label, int score, int max) {
    }

    public record RewriteSuggestion(String section, String issue, String suggestion) {
    }
}