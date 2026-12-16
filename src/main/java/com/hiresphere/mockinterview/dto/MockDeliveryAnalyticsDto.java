package com.hiresphere.mockinterview.dto;

import java.util.List;

public record MockDeliveryAnalyticsDto(
        Long sessionId,
        int confidenceScore,
        int answeredTurns,
        int totalWords,
        int avgWordsPerAnswer,
        int estimatedSpeakingSeconds,
        String concisenessVerdict,
        int fillerWordCount,
        double fillerRatePct,
        int hedgePhraseCount,
        int actionVerbCount,
        int metricMentionCount,
        List<FillerCountDto> topFillers,
        List<TurnDeliveryDto> turnBreakdown,
        List<String> coachingTips
) {
    public record FillerCountDto(String phrase, int count) {}

    public record TurnDeliveryDto(
            int turnNumber,
            String topic,
            int wordCount,
            int fillerCount,
            int hedgeCount,
            String pacingLabel
    ) {}
}