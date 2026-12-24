package com.hiresphere.admin.controller;

import com.hiresphere.analytics.service.ProductAnalyticsService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin Product Analytics", description = "Daily traffic, unique vs returning %, DAU/WAU/MAU, and conversion funnel")
@RestController
@RequestMapping("/api/v1/admin/analytics")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final ProductAnalyticsService analyticsService;

    @Operation(summary = "Get platform traffic, engagement, and conversion funnel overview")
    @GetMapping("/overview")
    public ApiResponse<ProductAnalyticsService.AnalyticsOverview> getOverview(
            @RequestParam(defaultValue = "14") int days) {
        return ApiResponse.ok(analyticsService.getOverview(days));
    }
}
