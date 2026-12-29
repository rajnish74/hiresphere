package com.hiresphere.rag.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.rag.service.RecruiterRagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Recruiter RAG Copilot", description = "Semantic vector search & grounded AI applicant comparison")
@RestController
@RequestMapping("/api/v1/recruiter/rag")
@PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
@RequiredArgsConstructor
public class RecruiterRagController {

    private final RecruiterRagService ragService;

    @Operation(summary = "Get RAG vector index status for the recruiter's company")
    @GetMapping("/status")
    public ApiResponse<RecruiterRagService.RagStatus> status(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(ragService.getStatus(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Re-index all company applicants into the semantic RAG store (PII-redacted)")
    @RateLimit(RateLimitPolicy.HEAVY_AI)
    @PostMapping("/sync")
    public ApiResponse<RecruiterRagService.SyncResult> sync(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(
                "RAG vector index synced",
                ragService.syncCompanyApplicants(Long.valueOf(jwt.getSubject()))
        );
    }

    @Operation(summary = "Ask a natural-language question grounded strictly in retrieved company applicants")
    @RateLimit(RateLimitPolicy.HEAVY_AI)
    @PostMapping("/ask")
    public ApiResponse<RecruiterRagService.AskResponse> ask(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RecruiterRagService.AskRequest request) {
        return ApiResponse.ok(ragService.askCopilot(Long.valueOf(jwt.getSubject()), request));
    }
}
