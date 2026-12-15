package com.hiresphere.brand.controller;

import com.hiresphere.brand.dto.CompanyReviewDto;
import com.hiresphere.brand.dto.UpsertReviewRequest;
import com.hiresphere.brand.service.CompanyReviewService;
import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/candidate/companies/{companyId}/reviews")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateReviewController {

    private final CompanyReviewService reviewService;

    @PostMapping
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<CompanyReviewDto> upsertReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long companyId,
            @Valid @RequestBody UpsertReviewRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Review published", reviewService.upsertCandidateReview(userId, companyId, request));
    }

    @DeleteMapping
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<Void> deleteReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long companyId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        reviewService.deleteCandidateReview(userId, companyId);
        return ApiResponse.ok("Review deleted", null);
    }
}