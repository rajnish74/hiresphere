package com.hiresphere.interview.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.interview.dto.GenerateTranscriptSummaryRequest;
import com.hiresphere.interview.dto.InterviewTranscriptSummaryDto;
import com.hiresphere.interview.service.InterviewTranscriptSummaryService;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Interview Transcript AI Summary", description = "AI-powered structured interview debriefs from raw transcripts")
@RestController
@RequestMapping("/api/v1/recruiter/interviews")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterTranscriptSummaryController {

    private final InterviewTranscriptSummaryService summaryService;

    @Operation(summary = "Get saved AI transcript summary for an interview")
    @GetMapping("/{interviewId}/transcript-summary")
    public ApiResponse<InterviewTranscriptSummaryDto> getSummary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long interviewId
    ) {
        Long recruiterId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(summaryService.getForRecruiter(recruiterId, interviewId));
    }

    @Operation(summary = "Generate or regenerate AI debrief summary from an interview transcript")
    @RateLimit(RateLimitPolicy.AI)
    @PostMapping("/{interviewId}/transcript-summary")
    public ApiResponse<InterviewTranscriptSummaryDto> generateSummary(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long interviewId,
            @Valid @RequestBody GenerateTranscriptSummaryRequest request
    ) {
        Long recruiterId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(
                "Interview AI debrief generated",
                summaryService.generateAndSave(recruiterId, interviewId, request.transcript())
        );
    }
}