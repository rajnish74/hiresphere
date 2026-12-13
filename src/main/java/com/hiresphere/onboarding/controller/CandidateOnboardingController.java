package com.hiresphere.onboarding.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.onboarding.dto.OnboardingPlanDto;
import com.hiresphere.onboarding.dto.ToggleTaskRequest;
import com.hiresphere.onboarding.service.OnboardingService;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidate/onboarding")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateOnboardingController {

    private final OnboardingService onboardingService;

    @GetMapping
    public ApiResponse<List<OnboardingPlanDto>> myPlans(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Onboarding checklists loaded", onboardingService.listCandidatePlans(userId));
    }

    @PatchMapping("/{planId}/tasks/{taskId}")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> toggleTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @PathVariable Long taskId,
            @Valid @RequestBody ToggleTaskRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Task status updated",
                onboardingService.toggleTaskAsCandidate(userId, planId, taskId, request));
    }
}