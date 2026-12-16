package com.hiresphere.proctoring.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.proctoring.dto.ProctoringReportDto;
import com.hiresphere.proctoring.dto.RecordTelemetryRequest;
import com.hiresphere.proctoring.service.ProctoringTelemetryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Proctoring Telemetry", description = "Anti-cheat behavioral telemetry and cross-candidate plagiarism checks")
@RestController
@RequiredArgsConstructor
public class ProctoringController {

    private final ProctoringTelemetryService telemetryService;

    @Operation(summary = "Record a candidate proctoring event or submission fingerprint")
    @PostMapping("/api/v1/candidates/me/screening/{assignmentId}/telemetry")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<ProctoringReportDto> recordEvent(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long assignmentId,
            @Valid @RequestBody RecordTelemetryRequest request) {
        return ApiResponse.ok(telemetryService.recordCandidateEvent(
                Long.valueOf(jwt.getSubject()), assignmentId, request));
    }

    @Operation(summary = "Get proctoring integrity & plagiarism report for a screening assignment")
    @GetMapping("/api/v1/recruiter/screening/{assignmentId}/integrity-report")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<ProctoringReportDto> getReport(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long assignmentId) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(jwt.getClaimAsString("role"));
        return ApiResponse.ok(telemetryService.getReportForRecruiter(
                Long.valueOf(jwt.getSubject()), isAdmin, assignmentId));
    }

    @Operation(summary = "Recompute integrity score and cross-candidate plagiarism similarity")
    @PostMapping("/api/v1/recruiter/screening/{assignmentId}/integrity-report/recompute")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<ProctoringReportDto> recompute(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long assignmentId) {
        boolean isAdmin = "ADMIN".equalsIgnoreCase(jwt.getClaimAsString("role"));
        return ApiResponse.ok(telemetryService.recomputeForRecruiter(
                Long.valueOf(jwt.getSubject()), isAdmin, assignmentId));
    }
}