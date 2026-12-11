package com.hiresphere.ai.controller;

import com.hiresphere.ai.resume.*;
import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Candidate AI", description = "AI help for your own profile")
@RestController
@RequestMapping("/api/v1/candidates/me/ai")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateResumeAiController {

    private final ResumeSkillSuggestionService service;
    private final ResumeProfileParserService parserService;
    private final JobApplicationAiService applicationAiService;

    public record TailorApplicationRequest(
            @jakarta.validation.constraints.NotNull Long jobId,
            String tone,
            @jakarta.validation.constraints.AssertTrue boolean consent
    ) {}

    @Operation(summary = "Suggest skills from my uploaded resume",
            description = "Reads your resume PDF, removes contact details and asks the AI which skills it mentions. "
                    + "Nothing is saved: you choose which ones to add. consent must be true")
    @PostMapping("/resume-skills")
    public ApiResponse<ResumeSkillSuggestions> resumeSkills(@AuthenticationPrincipal Jwt jwt,
                                                            @Valid @RequestBody ResumeSkillsRequest request) {
        return ApiResponse.ok(service.suggest(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Parse uploaded resume into profile fields",
            description = "Extracts headline, bio, skills, experience, education and projects for review before saving.")
    @PostMapping("/parse-resume")
    @RateLimit(RateLimitPolicy.AI)
    public ApiResponse<ResumeProfileParserService.ParsedResumeResponse> parseResume(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ResumeSkillsRequest request) {
        return ApiResponse.ok("Resume parsed for review",
                parserService.parse(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Generate tailored cover letter & resume suggestions for a job")
    @RateLimit(RateLimitPolicy.AI)
    @PostMapping("/tailor-application")
    public ApiResponse<JobApplicationAiService.TailoredApplicationResult> tailorApplication(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody TailorApplicationRequest request) {
        return ApiResponse.ok(applicationAiService.tailor(
                Long.valueOf(jwt.getSubject()), request.jobId(), request.tone()));
    }
}