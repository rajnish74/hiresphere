package com.hiresphere.assessment.controller;

import com.hiresphere.assessment.dto.AssessmentResponse;
import com.hiresphere.assessment.dto.StartAssessmentRequest;
import com.hiresphere.assessment.dto.SubmitAssessmentRequest;
import com.hiresphere.assessment.dto.VerifiedSkillBadge;
import com.hiresphere.assessment.service.SkillAssessmentService;
import com.hiresphere.common.dto.ApiResponse;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Skill Assessments", description = "Timed skill & aptitude tests with verified badges")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SkillAssessmentController {

    private final SkillAssessmentService service;

    @Operation(summary = "Start a 5-minute timed skill/aptitude assessment")
    @PreAuthorize("hasRole('CANDIDATE')")
    @PostMapping("/candidates/me/assessments/start")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AssessmentResponse> start(@AuthenticationPrincipal Jwt jwt,
                                                 @Valid @RequestBody StartAssessmentRequest req) {
        return ApiResponse.ok("Assessment started", service.start(Long.valueOf(jwt.getSubject()), req));
    }

    @Operation(summary = "Submit assessment answers for server-side grading")
    @PreAuthorize("hasRole('CANDIDATE')")
    @PostMapping("/candidates/me/assessments/{assessmentId}/submit")
    public ApiResponse<AssessmentResponse> submit(@AuthenticationPrincipal Jwt jwt,
                                                  @PathVariable Long assessmentId,
                                                  @Valid @RequestBody SubmitAssessmentRequest req) {
        return ApiResponse.ok("Assessment graded",
                service.submit(Long.valueOf(jwt.getSubject()), assessmentId, req.answers()));
    }

    @Operation(summary = "List candidate's past assessment attempts")
    @PreAuthorize("hasRole('CANDIDATE')")
    @GetMapping("/candidates/me/assessments")
    public ApiResponse<List<AssessmentResponse>> listMine(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(service.listMine(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Get verified skill badges for a candidate (visible to candidate & recruiters)")
    @PreAuthorize("hasAnyRole('CANDIDATE', 'RECRUITER', 'ADMIN')")
    @GetMapping("/candidates/{candidateUserId}/verified-badges")
    public ApiResponse<List<VerifiedSkillBadge>> verifiedBadges(@PathVariable Long candidateUserId) {
        return ApiResponse.ok(service.getVerifiedBadges(candidateUserId));
    }
}