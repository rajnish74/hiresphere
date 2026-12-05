package com.hiresphere.interview.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.interview.dto.InterviewPrepResponse;
import com.hiresphere.interview.service.InterviewKitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Candidate Interview Prep", description = "AI-generated interview preparation guides for shortlisted candidates")
@RestController
@RequestMapping("/api/v1/candidates/me/applications")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateInterviewPrepController {

    private final InterviewKitService interviewKitService;

    @Operation(summary = "Generate AI interview prep guide for a shortlisted application",
            description = "Available once an application is SHORTLISTED or INTERVIEW. Uses only role title, "
                    + "company name, and skill overlap.")
    @PostMapping("/{applicationId}/interview-prep")
    public ApiResponse<InterviewPrepResponse> generate(@AuthenticationPrincipal Jwt jwt,
                                                       @PathVariable Long applicationId) {
        return ApiResponse.ok(interviewKitService.generateCandidatePrep(Long.valueOf(jwt.getSubject()), applicationId));
    }
}