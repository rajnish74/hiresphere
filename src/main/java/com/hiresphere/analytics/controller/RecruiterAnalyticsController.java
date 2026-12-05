package com.hiresphere.analytics.controller;

import com.hiresphere.analytics.dto.RecruiterAnalyticsResponse;
import com.hiresphere.analytics.service.RecruiterAnalyticsService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Recruiter Analytics", description = "Hiring funnel conversion, velocity, daily trends, and job performance")
@RestController
@RequestMapping("/api/v1/recruiter/analytics")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterAnalyticsController {

    private final RecruiterAnalyticsService analyticsService;

    @Operation(summary = "Get hiring analytics for the recruiter's company")
    @GetMapping
    public ApiResponse<RecruiterAnalyticsResponse> overview(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "14") int days) {
        return ApiResponse.ok(analyticsService.getAnalytics(Long.valueOf(jwt.getSubject()), days));
    }
}