package com.hiresphere.onboarding.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.onboarding.dto.*;
import com.hiresphere.onboarding.service.OnboardingService;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recruiter/onboarding")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterOnboardingController {

    private final OnboardingService onboardingService;

    @GetMapping
    public ApiResponse<List<HiredCandidateOnboardingRowDto>> listCompanyHires(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Company onboarding list loaded", onboardingService.listCompanyHires(userId));
    }

    @PostMapping("/applications/{applicationId}/start")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> startOnboarding(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody(required = false) StartOnboardingRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Onboarding checklist created",
                onboardingService.startForApplication(userId, applicationId, request));
    }

    @PatchMapping("/{planId}")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> updatePlan(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @Valid @RequestBody UpdatePlanRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Onboarding details updated",
                onboardingService.updatePlan(userId, planId, request));
    }

    @PostMapping("/{planId}/tasks")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> addTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @Valid @RequestBody AddTaskRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Onboarding task added", onboardingService.addTask(userId, planId, request));
    }

    @DeleteMapping("/{planId}/tasks/{taskId}")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> deleteTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @PathVariable Long taskId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Onboarding task removed", onboardingService.deleteTask(userId, planId, taskId));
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
        return ApiResponse.ok("Onboarding task updated",
                onboardingService.toggleTaskAsRecruiter(userId, planId, taskId, request));
    }

    @GetMapping("/{planId}/tasks/{taskId}/attachment")
    public ResponseEntity<Resource> downloadAttachment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @PathVariable Long taskId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        TaskAttachmentDownload dl = onboardingService.downloadAttachmentAsRecruiter(userId, planId, taskId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + dl.fileName().replace("\"", "") + "\"")
                .contentType(MediaType.parseMediaType(dl.contentType()))
                .body(dl.resource());
    }

    @PostMapping("/{planId}/tasks/{taskId}/review")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> reviewTask(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @PathVariable Long taskId,
            @Valid @RequestBody ReviewTaskRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(
                request.approved() ? "Document verified and locked" : "Re-upload requested from candidate",
                onboardingService.reviewTaskAsRecruiter(userId, planId, taskId, request)
        );
    }
}