package com.hiresphere.recommendation.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.recommendation.dto.RecommendationFeedResponse;
import com.hiresphere.recommendation.service.HybridRecommendationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Job Recommendations", description = "Hybrid multi-signal personalized job recommendations with Redis caching")
@RestController
@RequestMapping("/api/v1/candidates/me/recommendations")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class RecommendationController {

    private final HybridRecommendationService service;

    @Operation(summary = "Get personalized hybrid-ranked job recommendations (Redis cached)")
    @GetMapping
    public ApiResponse<RecommendationFeedResponse> getRecommendations(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean refresh) {
        return ApiResponse.ok(service.recommendForCandidate(Long.valueOf(jwt.getSubject()), refresh));
    }
}