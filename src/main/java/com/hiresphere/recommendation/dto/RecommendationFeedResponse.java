package com.hiresphere.recommendation.dto;

import java.util.List;

public record RecommendationFeedResponse(
        String cacheStatus,
        long computeTimeMs,
        int candidatesEvaluatedJobs,
        List<RecommendedJobDto> recommendations
) {}