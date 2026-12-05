package com.hiresphere.interview.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.interview.dto.InterviewKitResponse;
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

@Tag(name = "Recruiter Interview Kit", description = "AI-generated structured interview kits for recruiters")
@RestController
@RequestMapping("/api/v1/recruiter/applications")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterInterviewKitController {

    private final InterviewKitService interviewKitService;

    @Operation(summary = "Generate AI interview kit for an application",
            description = "Builds 5 structured technical interview questions and evaluation rubrics using only "
                    + "role title and skill gaps (never candidate PII or resume text).")
    @PostMapping("/{applicationId}/interview-kit")
    public ApiResponse<InterviewKitResponse> generate(@AuthenticationPrincipal Jwt jwt,
                                                      @PathVariable Long applicationId) {
        return ApiResponse.ok(interviewKitService.generateRecruiterKit(Long.valueOf(jwt.getSubject()), applicationId));
    }
}