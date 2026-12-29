package com.hiresphere.analytics.controller;

import com.hiresphere.analytics.service.ProductAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Product Analytics (Public)", description = "Lightweight first-party pageview and funnel event ingestion")
@RestController
@RequestMapping("/api/v1/public/analytics")
@RequiredArgsConstructor
public class PublicAnalyticsController {

    private final ProductAnalyticsService analyticsService;

    @Operation(summary = "Record a page view or product funnel event")
    @RateLimit(RateLimitPolicy.PUBLIC)
    @PostMapping("/track")
    public ResponseEntity<Void> track(
            @RequestBody ProductAnalyticsService.TrackEventRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        Long userId = null;
        String role = "ANON";
        if (jwt != null) {
            try {
                userId = Long.valueOf(jwt.getSubject());
            } catch (NumberFormatException ignored) {
                // ignore non-numeric subject
            }
            Object r = jwt.getClaim("role");
            if (r != null) {
                role = String.valueOf(r);
            }
        }
        analyticsService.recordEvent(request, userId, role);
        return ResponseEntity.noContent().build();
    }
}
