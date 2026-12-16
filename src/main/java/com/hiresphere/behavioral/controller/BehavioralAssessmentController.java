package com.hiresphere.behavioral.controller;

import com.hiresphere.behavioral.dto.BehavioralAssessmentDto;
import com.hiresphere.behavioral.dto.SubmitBehavioralRequest;
import com.hiresphere.behavioral.service.BehavioralAssessmentService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Behavioral Assessments", description = "Situational judgment work-style assessments & competency profiles")
@RestController
@RequiredArgsConstructor
public class BehavioralAssessmentController {

    private final BehavioralAssessmentService service;

    @Operation(summary = "Assign behavioral work-style assessment to an applicant")
    @PostMapping("/api/v1/recruiter/applications/{applicationId}/behavioral")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<BehavioralAssessmentDto> assign(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId) {
        return ApiResponse.ok(service.assign(Long.valueOf(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Get behavioral assessment profile for recruiter")
    @GetMapping("/api/v1/recruiter/applications/{applicationId}/behavioral")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<BehavioralAssessmentDto> getForRecruiter(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId) {
        return ApiResponse.ok(service.getForRecruiter(Long.valueOf(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Get assigned behavioral assessment scenarios for current candidate")
    @GetMapping("/api/v1/candidates/me/applications/{applicationId}/behavioral")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<BehavioralAssessmentDto> getForCandidate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId) {
        return ApiResponse.ok(service.getForCandidate(Long.valueOf(jwt.getSubject()), applicationId));
    }

    @Operation(summary = "Submit candidate responses to behavioral assessment")
    @PostMapping("/api/v1/candidates/me/applications/{applicationId}/behavioral/submit")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<BehavioralAssessmentDto> submit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody SubmitBehavioralRequest request) {
        return ApiResponse.ok(service.submit(Long.valueOf(jwt.getSubject()), applicationId, request));
    }
}