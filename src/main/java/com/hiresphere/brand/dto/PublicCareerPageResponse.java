package com.hiresphere.brand.dto;

import java.util.List;

public record PublicCareerPageResponse(
        CareerPageDto page,
        List<PublicCareerJobDto> openJobs,
        ReviewSummaryDto reviewSummary,
        List<CompanyReviewDto> reviews
) {
}