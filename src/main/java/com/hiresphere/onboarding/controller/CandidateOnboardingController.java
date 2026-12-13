package com.hiresphere.onboarding.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.onboarding.dto.OnboardingPlanDto;
import com.hiresphere.onboarding.dto.TaskAttachmentDownload;
import com.hiresphere.onboarding.dto.ToggleTaskRequest;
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
import org.springframework.web.multipart.MultipartFile;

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

    @PostMapping(value = "/{planId}/tasks/{taskId}/attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<OnboardingPlanDto> uploadAttachment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @PathVariable Long taskId,
            @RequestParam("file") MultipartFile file
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Document uploaded and task completed",
                onboardingService.uploadTaskAttachment(userId, planId, taskId, file));
    }

    @GetMapping("/{planId}/tasks/{taskId}/attachment")
    public ResponseEntity<Resource> downloadAttachment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long planId,
            @PathVariable Long taskId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        TaskAttachmentDownload dl = onboardingService.downloadAttachmentAsCandidate(userId, planId, taskId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + dl.fileName().replace("\"", "") + "\"")
                .contentType(MediaType.parseMediaType(dl.contentType()))
                .body(dl.resource());
    }
}