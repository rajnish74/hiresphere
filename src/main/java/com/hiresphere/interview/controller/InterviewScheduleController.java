package com.hiresphere.interview.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.interview.dto.ConfirmSlotRequest;
import com.hiresphere.interview.dto.InterviewResponse;
import com.hiresphere.interview.dto.ProposeInterviewRequest;
import com.hiresphere.interview.service.InterviewScheduleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Tag(name = "Interview Scheduling", description = "Propose interview slots, confirm times, complete sessions, and export .ics calendar invites")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class InterviewScheduleController {

    private final InterviewScheduleService scheduleService;

    @Operation(summary = "Propose interview slots for an application (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @PostMapping("/recruiter/applications/{applicationId}/interviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<InterviewResponse> propose(@AuthenticationPrincipal Jwt jwt,
                                                  @PathVariable Long applicationId,
                                                  @Valid @RequestBody ProposeInterviewRequest request) {
        return ApiResponse.ok("Interview slots proposed",
                scheduleService.propose(userId(jwt), applicationId, request));
    }

    @Operation(summary = "List interviews for an application (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @GetMapping("/recruiter/applications/{applicationId}/interviews")
    public ApiResponse<List<InterviewResponse>> listForRecruiter(@AuthenticationPrincipal Jwt jwt,
                                                                 @PathVariable Long applicationId) {
        return ApiResponse.ok(scheduleService.listForRecruiter(userId(jwt), applicationId));
    }

    @Operation(summary = "List all interviews across all jobs (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @GetMapping("/recruiter/interviews")
    public ApiResponse<List<InterviewResponse>> listAllForRecruiter(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(scheduleService.listAllForRecruiter(userId(jwt)));
    }

    @Operation(summary = "Mark an interview as completed and close the live room (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @PostMapping("/recruiter/interviews/{interviewId}/complete")
    public ApiResponse<InterviewResponse> complete(@AuthenticationPrincipal Jwt jwt,
                                                   @PathVariable Long interviewId) {
        return ApiResponse.ok("Interview marked as completed",
                scheduleService.completeByRecruiter(userId(jwt), interviewId));
    }

    @Operation(summary = "Cancel a scheduled or proposed interview with optional reason (Recruiter)")
    @PreAuthorize("hasRole('RECRUITER')")
    @PostMapping("/recruiter/interviews/{interviewId}/cancel")
    public ApiResponse<InterviewResponse> cancel(@AuthenticationPrincipal Jwt jwt,
                                                 @PathVariable Long interviewId,
                                                 @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return ApiResponse.ok("Interview cancelled",
                scheduleService.cancelByRecruiter(userId(jwt), interviewId, reason));
    }

    @Operation(summary = "List interviews for my application (Candidate)")
    @PreAuthorize("hasRole('CANDIDATE')")
    @GetMapping("/candidates/me/applications/{applicationId}/interviews")
    public ApiResponse<List<InterviewResponse>> listForCandidate(@AuthenticationPrincipal Jwt jwt,
                                                                 @PathVariable Long applicationId) {
        return ApiResponse.ok(scheduleService.listForCandidate(userId(jwt), applicationId));
    }

    @Operation(summary = "List all my interviews across all applications (Candidate)")
    @PreAuthorize("hasRole('CANDIDATE')")
    @GetMapping("/candidates/me/interviews")
    public ApiResponse<List<InterviewResponse>> listAllForCandidate(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(scheduleService.listAllForCandidate(userId(jwt)));
    }

    @Operation(summary = "Confirm one proposed interview slot (Candidate)")
    @PreAuthorize("hasRole('CANDIDATE')")
    @PostMapping("/candidates/me/interviews/{interviewId}/confirm")
    public ApiResponse<InterviewResponse> confirm(@AuthenticationPrincipal Jwt jwt,
                                                  @PathVariable Long interviewId,
                                                  @Valid @RequestBody ConfirmSlotRequest request) {
        return ApiResponse.ok("Interview slot confirmed",
                scheduleService.confirmSlot(userId(jwt), interviewId, request.slotId()));
    }

    @Operation(summary = "Download RFC 5545 .ics calendar invite for a confirmed interview")
    @PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
    @GetMapping("/interviews/{interviewId}/ics")
    public ResponseEntity<byte[]> downloadIcs(@AuthenticationPrincipal Jwt jwt,
                                              @PathVariable Long interviewId) {
        InterviewScheduleService.IcsDownload file = scheduleService.downloadIcs(userId(jwt), interviewId);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType("text/calendar; charset=utf-8"))
                .body(file.content());
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}