package com.hiresphere.mockinterview.service;

import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.mockinterview.dto.MockDeliveryAnalyticsDto;
import com.hiresphere.mockinterview.dto.MockDeliveryAnalyticsDto.FillerCountDto;
import com.hiresphere.mockinterview.dto.MockDeliveryAnalyticsDto.TurnDeliveryDto;
import com.hiresphere.mockinterview.entity.MockInterviewSession;
import com.hiresphere.mockinterview.entity.MockInterviewTurn;
import com.hiresphere.mockinterview.repository.MockInterviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class MockDeliveryAnalyticsService {

    private static final List<String> FILLER_PHRASES = List.of(
            "um", "uh", "like", "basically", "actually", "literally",
            "you know", "sort of", "kind of", "so yeah", "i mean"
    );

    private static final List<String> HEDGE_PHRASES = List.of(
            "i think", "maybe", "probably", "i guess", "not sure", "might be", "possibly"
    );

    private static final Set<String> ACTION_VERBS = Set.of(
            "designed", "built", "implemented", "optimized", "reduced", "scaled",
            "migrated", "architected", "automated", "improved", "deployed", "led",
            "resolved", "refactored", "accelerated", "delivered", "created", "engineered"
    );

    private static final Pattern WORD_PATTERN = Pattern.compile("[a-zA-Z0-9']+");
    private static final Pattern METRIC_PATTERN = Pattern.compile("\\b\\d+(\\.\\d+)?(%|x|ms|s|kb|mb|gb|k|m|\\+)?\\b", Pattern.CASE_INSENSITIVE);

    private final MockInterviewRepository mockInterviewRepository;

    @Transactional(readOnly = true)
    public MockDeliveryAnalyticsDto analyze(Long candidateUserId, Long sessionId) {
        MockInterviewSession session = mockInterviewRepository.findByIdAndCandidateUserId(sessionId, candidateUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Mock interview session not found"));

        List<MockInterviewTurn> turns = session.getTurns().stream()
                .sorted(Comparator.comparingInt(MockInterviewTurn::getTurnNumber))
                .toList();

        int answeredTurns = 0;
        int totalWords = 0;
        int totalFillers = 0;
        int totalHedges = 0;
        int totalActionVerbs = 0;
        int totalMetrics = 0;
        Map<String, Integer> fillerCounts = new LinkedHashMap<>();
        List<TurnDeliveryDto> turnBreakdown = new ArrayList<>();

        for (MockInterviewTurn turn : turns) {
            String answer = turn.getCandidateAnswer();
            if (answer == null || answer.isBlank()) {
                continue;
            }
            answeredTurns++;
            String lower = answer.toLowerCase(Locale.ROOT);
            List<String> words = extractWords(lower);
            int wc = words.size();
            totalWords += wc;

            int turnFillers = 0;
            for (String phrase : FILLER_PHRASES) {
                int count = countPhrase(lower, phrase);
                if (count > 0) {
                    turnFillers += count;
                    fillerCounts.merge(phrase, count, Integer::sum);
                }
            }
            totalFillers += turnFillers;

            int turnHedges = 0;
            for (String hedge : HEDGE_PHRASES) {
                turnHedges += countPhrase(lower, hedge);
            }
            totalHedges += turnHedges;

            for (String w : words) {
                if (ACTION_VERBS.contains(w)) {
                    totalActionVerbs++;
                }
            }
            totalMetrics += countRegex(METRIC_PATTERN, answer);

            String pacing = wc < 25 ? "TOO_BRIEF" : (wc > 220 ? "RAMBLING" : "OPTIMAL");
            turnBreakdown.add(new TurnDeliveryDto(
                    turn.getTurnNumber(), turn.getTopic(), wc, turnFillers, turnHedges, pacing));
        }

        if (answeredTurns == 0 || totalWords == 0) {
            return new MockDeliveryAnalyticsDto(
                    session.getId(), 0, 0, 0, 0, 0, "NO_DATA",
                    0, 0.0, 0, 0, 0, List.of(), List.of(),
                    List.of("Answer at least one mock interview question to unlock delivery analytics.")
            );
        }

        int avgWords = (int) Math.round((double) totalWords / answeredTurns);
        int estSeconds = (int) Math.round((totalWords / 135.0) * 60.0);
        double fillerRatePct = Math.round(((totalFillers * 100.0) / totalWords) * 10.0) / 10.0;
        String verdict = avgWords < 30 ? "TOO_BRIEF" : (avgWords > 210 ? "RAMBLING" : "OPTIMAL");

        // Confidence Score (100 baseline)
        int score = 92;
        score -= (int) Math.min(35, Math.round(fillerRatePct * 5.0));
        score -= Math.min(20, totalHedges * 4);
        if ("TOO_BRIEF".equals(verdict)) score -= 14;
        if ("RAMBLING".equals(verdict)) score -= 10;
        if (totalActionVerbs >= answeredTurns) score += 4;
        if (totalMetrics >= 1) score += 4;
        score = Math.max(20, Math.min(100, score));

        List<FillerCountDto> topFillers = fillerCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(6)
                .map(e -> new FillerCountDto(e.getKey(), e.getValue()))
                .toList();

        List<String> tips = buildTips(fillerRatePct, totalHedges, verdict, totalActionVerbs, totalMetrics);

        return new MockDeliveryAnalyticsDto(
                session.getId(),
                score,
                answeredTurns,
                totalWords,
                avgWords,
                estSeconds,
                verdict,
                totalFillers,
                fillerRatePct,
                totalHedges,
                totalActionVerbs,
                totalMetrics,
                topFillers,
                turnBreakdown,
                tips
        );
    }

    private List<String> buildTips(double fillerRate, int hedges, String verdict, int verbs, int metrics) {
        List<String> tips = new ArrayList<>();
        if (fillerRate >= 3.0) {
            tips.add("Pause silently for 1 second instead of using filler words (current filler rate: " + fillerRate + "%).");
        }
        if (hedges >= 2) {
            tips.add("Replace hedging phrases ('I think', 'maybe', 'probably') with direct statements of what you built.");
        }
        if ("TOO_BRIEF".equals(verdict)) {
            tips.add("Expand answers to 60–150 words using STAR structure (Context, Tradeoff, Result).");
        } else if ("RAMBLING".equals(verdict)) {
            tips.add("Tighten answers under 180 words — lead with the core architecture decision first.");
        }
        if (metrics == 0) {
            tips.add("Add at least 1 concrete metric (latency ms, % speedup, scale) to make answers memorable.");
        }
        if (verbs == 0) {
            tips.add("Use strong ownership verbs ('designed', 'optimized', 'reduced', 'scaled').");
        }
        if (tips.isEmpty()) {
            tips.add("Strong, concise delivery with low filler density — ready for live technical rounds!");
        }
        return tips.stream().limit(3).toList();
    }

    private List<String> extractWords(String text) {
        List<String> words = new ArrayList<>();
        Matcher m = WORD_PATTERN.matcher(text);
        while (m.find()) {
            words.add(m.group());
        }
        return words;
    }

    private int countPhrase(String lowerText, String phrase) {
        Pattern p = Pattern.compile("\\b" + Pattern.quote(phrase) + "\\b");
        return countRegex(p, lowerText);
    }

    private int countRegex(Pattern pattern, String text) {
        int count = 0;
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            count++;
        }
        return count;
    }
}