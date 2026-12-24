package com.hiresphere.apikey.controller;

import com.hiresphere.apikey.service.ApiKeyService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Recruiter API Keys", description = "Create, list, and revoke scoped public API keys for employer integrations")
@RestController
@RequestMapping("/api/v1/recruiter/api-keys")
@PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
@RequiredArgsConstructor
public class RecruiterApiKeyController {

    private final ApiKeyService apiKeyService;

    @Operation(summary = "List all API keys for the recruiter's company")
    @GetMapping
    public ApiResponse<List<ApiKeyService.ApiKeySummary>> list(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(apiKeyService.listKeys(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Generate a new scoped API key (raw secret returned once)")
    @PostMapping
    public ApiResponse<ApiKeyService.CreatedApiKeyResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ApiKeyService.CreateApiKeyRequest request) {
        return ApiResponse.ok(
                "API key generated. Copy it now — it will not be shown again.",
                apiKeyService.createKey(Long.valueOf(jwt.getSubject()), request)
        );
    }

    @Operation(summary = "Revoke an active API key immediately")
    @DeleteMapping("/{keyId}")
    public ApiResponse<Void> revoke(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long keyId) {
        apiKeyService.revokeKey(Long.valueOf(jwt.getSubject()), keyId);
        return ApiResponse.ok("API key revoked", null);
    }
}
