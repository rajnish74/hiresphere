package com.hiresphere.recommendation.dto;

import java.math.BigDecimal;
import java.util.List;

public record RecommendedJobDto(
        Long jobId,
        String title,
        String companyName,
        String location,
        String workMode,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        int hybridScore,
        int skillGraphScore,
        int scoreLift,
        List<String> reasons
) {}