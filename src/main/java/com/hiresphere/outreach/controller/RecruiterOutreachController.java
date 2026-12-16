package com.hiresphere.outreach.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.outreach.dto.CreateOutreachSequenceRequest;
import com.hiresphere.outreach.dto.EnrollCandidateRequest;
import com.hiresphere.outreach.dto.OutreachAiDraftDto;
import com.hiresphere.outreach.dto.OutreachAiDraftRequest;
import com.hiresphere.outreach.dto.OutreachDispatchResponse;
import com.hiresphere.outreach.dto.OutreachEnrollmentDto;
import com.hiresphere.outreach.dto.OutreachSequenceDto;
import com.hiresphere.outreach.service.OutreachAiService;
import com.hiresphere.outreach.service.OutreachSequenceService;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Recruiter Outreach Sequences", description = "Automated multi-step candidate email drip campaigns")
@RestController
@RequestMapping("/api/v1/recruiter/outreach")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterOutreachController {

    private final OutreachSequenceService sequenceService;
    private final OutreachAiService aiService;

    @Operation(summary = "List all outreach sequences for the recruiter")
    @GetMapping("/sequences")
    public ApiResponse<List<OutreachSequenceDto>> listSequences(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(sequenceService.listForRecruiter(Long.parseLong(jwt.getSubject())));
    }

    @Operation(summary = "Create a new multi-step outreach sequence")
    @PostMapping("/sequences")
    public ApiResponse<OutreachSequenceDto> createSequence(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateOutreachSequenceRequest request
    ) {
        return ApiResponse.ok(
                "Outreach sequence created",
                sequenceService.createSequence(Long.parseLong(jwt.getSubject()), request)
        );
    }

    @Operation(summary = "Pause or resume a sequence")
    @PatchMapping("/sequences/{sequenceId}/status")
    public ApiResponse<OutreachSequenceDto> updateSequenceStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long sequenceId,
            @RequestParam String status
    ) {
        return ApiResponse.ok(sequenceService.updateSequenceStatus(Long.parseLong(jwt.getSubject()), sequenceId, status));
    }

    @Operation(summary = "Delete an outreach sequence")
    @DeleteMapping("/sequences/{sequenceId}")
    public ApiResponse<Void> deleteSequence(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long sequenceId
    ) {
        sequenceService.deleteSequence(Long.parseLong(jwt.getSubject()), sequenceId);
        return ApiResponse.ok("Sequence deleted", null);
    }

    @Operation(summary = "List enrolled candidates in a sequence")
    @GetMapping("/sequences/{sequenceId}/enrollments")
    public ApiResponse<List<OutreachEnrollmentDto>> listEnrollments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long sequenceId
    ) {
        return ApiResponse.ok(sequenceService.listEnrollments(Long.parseLong(jwt.getSubject()), sequenceId));
    }

    @Operation(summary = "Enroll a candidate in an outreach sequence")
    @PostMapping("/sequences/{sequenceId}/enrollments")
    public ApiResponse<OutreachEnrollmentDto> enrollCandidate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long sequenceId,
            @Valid @RequestBody EnrollCandidateRequest request
    ) {
        return ApiResponse.ok(
                "Candidate enrolled in sequence",
                sequenceService.enrollCandidate(Long.parseLong(jwt.getSubject()), sequenceId, request)
        );
    }

    @Operation(summary = "Update candidate enrollment status (ACTIVE, PAUSED, REPLIED, STOPPED)")
    @PatchMapping("/enrollments/{enrollmentId}/status")
    public ApiResponse<OutreachEnrollmentDto> updateEnrollmentStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long enrollmentId,
            @RequestParam String status
    ) {
        return ApiResponse.ok(sequenceService.updateEnrollmentStatus(Long.parseLong(jwt.getSubject()), enrollmentId, status));
    }

    @Operation(summary = "Immediately dispatch due outreach emails for a sequence")
    @PostMapping("/sequences/{sequenceId}/dispatch-now")
    public ApiResponse<OutreachDispatchResponse> dispatchNow(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long sequenceId,
            @RequestParam(defaultValue = "false") boolean forceNextStep
    ) {
        return ApiResponse.ok(
                "Dispatch run completed",
                sequenceService.dispatchNowForSequence(Long.parseLong(jwt.getSubject()), sequenceId, forceNextStep)
        );
    }

    @Operation(summary = "Draft a 3-step outreach sequence using AI")
    @RateLimit(RateLimitPolicy.AI)
    @PostMapping("/ai-draft")
    public ApiResponse<OutreachAiDraftDto> aiDraft(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody OutreachAiDraftRequest request
    ) {
        return ApiResponse.ok(aiService.draftSequence(Long.parseLong(jwt.getSubject()), request.jobTitle(), request.pitchNotes()));
    }
}