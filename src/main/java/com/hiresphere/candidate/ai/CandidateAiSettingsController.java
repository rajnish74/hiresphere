package com.hiresphere.candidate.ai;

import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Candidate AI settings", description = "Your choice about AI reading your applications")
@RestController
@RequestMapping("/api/v1/candidates/me/ai-settings")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateAiSettingsController {

    private final CandidateAiSettingsService service;

    public record UpdateRequest(@NotNull Boolean allowAiReview) {
    }

    @Operation(summary = "My AI settings", description = "allowAiReview is false until you turn it on")
    @GetMapping
    public ApiResponse<CandidateAiSettingsService.Settings> get(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(service.get(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Allow or stop AI reading my applications",
            description = "When on, a recruiter can ask an AI to summarise your application. The AI sees your skill "
                    + "names, years of experience, past job titles and your cover letter with contact details "
                    + "removed. It never sees your name, email, phone, employers or schools. When off, the recruiter "
                    + "gets a plain summary built by our own code and nothing is sent to the AI provider")
    @PutMapping
    public ApiResponse<CandidateAiSettingsService.Settings> update(@AuthenticationPrincipal Jwt jwt,
                                                                   @Valid @RequestBody UpdateRequest request) {
        return ApiResponse.ok(service.update(Long.valueOf(jwt.getSubject()), request.allowAiReview()));
    }
}