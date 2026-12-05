package com.hiresphere.scorecard;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ScorecardDtos {

    private ScorecardDtos() {}

    public record SaveScorecardRequest(
            @NotBlank @Size(max = 80) String roundName,
            @Min(1) @Max(5) int technicalRating,
            @Min(1) @Max(5) int problemSolvingRating,
            @Min(1) @Max(5) int communicationRating,
            @Min(1) @Max(5) int cultureFitRating,
            @NotNull HireRecommendation recommendation,
            @Size(max = 1500) String strengths,
            @Size(max = 1500) String concerns,
            @Size(max = 2000) String summary
    ) {}

    public record ScorecardItem(
            Long id,
            Long applicationId,
            String reviewerName,
            String roundName,
            int technicalRating,
            int problemSolvingRating,
            int communicationRating,
            int cultureFitRating,
            double overallScore,
            HireRecommendation recommendation,
            String strengths,
            String concerns,
            String summary,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static ScorecardItem from(InterviewScorecard sc) {
            return new ScorecardItem(
                    sc.getId(),
                    sc.getApplicationId(),
                    sc.getReviewerName(),
                    sc.getRoundName(),
                    sc.getTechnicalRating(),
                    sc.getProblemSolvingRating(),
                    sc.getCommunicationRating(),
                    sc.getCultureFitRating(),
                    sc.getOverallScore(),
                    sc.getRecommendation(),
                    sc.getStrengths(),
                    sc.getConcerns(),
                    sc.getSummary(),
                    sc.getCreatedAt(),
                    sc.getUpdatedAt()
            );
        }
    }

    public record ScorecardSummaryResponse(
            Long applicationId,
            int totalRounds,
            double averageScore,
            int strongHireCount,
            int hireCount,
            int leanNoCount,
            int noHireCount,
            List<ScorecardItem> scorecards
    ) {}
}