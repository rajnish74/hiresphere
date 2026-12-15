package com.hiresphere.brand.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PublicCareerJobDto(
        Long id,
        String title,
        String location,
        String jobType,
        String workMode,
        BigDecimal salaryMin,
        BigDecimal salaryMax,
        String currency,
        String salaryPeriod,
        Instant publishedAt
) {
}