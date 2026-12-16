package com.hiresphere.worksample.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import com.hiresphere.worksample.dto.*;
import com.hiresphere.worksample.service.WorkSampleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Work-Sample Projects", description = "Take-home mini-project assignments, submissions, and rubric grading")
@RestController
@RequiredArgsConstructor
public class WorkSampleController {

    private final WorkSampleService workSampleService;

    @Operation(summary = "Draft a role-specific work-sample brief using AI")
    @PostMapping("/api/v1/recruiter/applications/{applicationId}/work-sample/ai-draft")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @RateLimit(RateLimitPolicy.AI)
    public ApiResponse<WorkSampleDraftDto> draftWithAi(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId) {
        return ApiResponse.ok(workSampleService.draftWithAi(Long.valueOf(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Assign a work-sample project to an applicant")
    @PostMapping("/api/v1/recruiter/applications/{applicationId}/work-sample")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<WorkSampleAssignmentDto> assign(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody AssignWorkSampleRequest request) {
        return ApiResponse.ok(workSampleService.assign(Long.valueOf(jwt.getSubject()), applicationId, request));
    }

    @Operation(summary = "Get work-sample project status for recruiter")
    @GetMapping("/api/v1/recruiter/applications/{applicationId}/work-sample")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<WorkSampleAssignmentDto> getForRecruiter(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId) {
        return ApiResponse.ok(workSampleService.getForRecruiter(Long.valueOf(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Grade a submitted work-sample project on 4 rubric axes")
    @PostMapping("/api/v1/recruiter/applications/{applicationId}/work-sample/evaluate")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<WorkSampleAssignmentDto> evaluate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody EvaluateWorkSampleRequest request) {
        return ApiResponse.ok(workSampleService.evaluate(Long.valueOf(jwt.getSubject()), applicationId, request));
    }

    @Operation(summary = "Get assigned work-sample project for current candidate")
    @GetMapping("/api/v1/candidates/me/applications/{applicationId}/work-sample")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<WorkSampleAssignmentDto> getForCandidate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId) {
        return ApiResponse.ok(workSampleService.getForCandidate(Long.valueOf(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Submit repository URL and architecture notes for work-sample project")
    @PostMapping("/api/v1/candidates/me/applications/{applicationId}/work-sample/submit")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<WorkSampleAssignmentDto> submit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody SubmitWorkSampleRequest request) {
        return ApiResponse.ok(workSampleService.submit(Long.valueOf(jwt.getSubject()), applicationId, request));
    }
}