package com.hiresphere.screening.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.screening.dto.SaveScreeningTestRequest;
import com.hiresphere.screening.dto.SaveScreeningTestRequest.QuestionInput;
import com.hiresphere.screening.dto.ScreeningAssignmentResponse;
import com.hiresphere.screening.dto.ScreeningTestResponse;
import com.hiresphere.screening.dto.SubmitScreeningRequest;
import com.hiresphere.screening.service.ScreeningService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Recruiter Screening OA", description = "Per-job Round 1 screening tests, proctoring, and auto-shortlisting")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ScreeningController {

    private final ScreeningService service;

    @Operation(summary = "Create or update a job's Round 1 screening test")
    @PreAuthorize("hasRole('RECRUITER')")
    @PutMapping("/recruiter/jobs/{jobId}/screening-test")
    public ApiResponse<ScreeningTestResponse> saveTest(@AuthenticationPrincipal Jwt jwt,
                                                       @PathVariable Long jobId,
                                                       @Valid @RequestBody SaveScreeningTestRequest req) {
        return ApiResponse.ok("Screening test saved", service.saveTest(userId(jwt), jobId, req));
    }

    @Operation(summary = "Get a job's Round 1 screening test (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @GetMapping("/recruiter/jobs/{jobId}/screening-test")
    public ApiResponse<ScreeningTestResponse> getTest(@AuthenticationPrincipal Jwt jwt,
                                                      @PathVariable Long jobId) {
        return ApiResponse.ok(service.getTestForRecruiter(userId(jwt), jobId));
    }

    @Operation(summary = "AI-draft 5 role-specific screening MCQs for recruiter review")
    @PreAuthorize("hasRole('RECRUITER')")
    @PostMapping("/recruiter/jobs/{jobId}/screening-test/ai-draft")
    public ApiResponse<List<QuestionInput>> aiDraft(@AuthenticationPrincipal Jwt jwt,
                                                    @PathVariable Long jobId) {
        return ApiResponse.ok(service.draftAiQuestions(userId(jwt), jobId));
    }

    @Operation(summary = "Assign the job's Round 1 screening test to an applicant")
    @PreAuthorize("hasRole('RECRUITER')")
    @PostMapping("/recruiter/applications/{applicationId}/screening-assign")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ScreeningAssignmentResponse> assign(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long applicationId) {
        return ApiResponse.ok("Screening test assigned", service.assignToApplication(userId(jwt), applicationId));
    }

    @Operation(summary = "View applicant's screening OA status, score, and proctoring report (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @GetMapping("/recruiter/applications/{applicationId}/screening")
    public ApiResponse<ScreeningAssignmentResponse> getForRecruiter(@AuthenticationPrincipal Jwt jwt,
                                                                    @PathVariable Long applicationId) {
        return ApiResponse.ok(service.getForRecruiter(userId(jwt), applicationId));
    }

    @Operation(summary = "View assigned Round 1 screening test for my application (Candidate)")
    @PreAuthorize("hasRole('CANDIDATE')")
    @GetMapping("/candidates/me/applications/{applicationId}/screening")
    public ApiResponse<ScreeningAssignmentResponse> getForCandidate(@AuthenticationPrincipal Jwt jwt,
                                                                    @PathVariable Long applicationId) {
        return ApiResponse.ok(service.getForCandidate(userId(jwt), applicationId));
    }

    @Operation(summary = "Submit Round 1 screening test answers with tab-switch proctoring count (Candidate)")
    @PreAuthorize("hasRole('CANDIDATE')")
    @PostMapping("/candidates/me/screening/{assignmentId}/submit")
    public ApiResponse<ScreeningAssignmentResponse> submit(@AuthenticationPrincipal Jwt jwt,
                                                           @PathVariable Long assignmentId,
                                                           @Valid @RequestBody SubmitScreeningRequest req) {
        return ApiResponse.ok("Screening test submitted", service.submitByCandidate(userId(jwt), assignmentId, req));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}