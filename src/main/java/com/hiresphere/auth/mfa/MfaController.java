package com.hiresphere.auth.mfa;

import com.hiresphere.auth.dto.AuthResponse;
import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "MFA", description = "Two-Factor Authentication (TOTP & Backup Codes)")
@RestController
@RequestMapping("/api/v1/auth/mfa")
@RequiredArgsConstructor
public class MfaController {

    private final MfaService mfaService;

    public record CodeRequest(@NotBlank String code) {}
    public record VerifyLoginRequest(@NotBlank String challengeToken, @NotBlank String code) {}
    public record DisableMfaRequest(@NotBlank String password, @NotBlank String code) {}

    @GetMapping("/status")
    public ApiResponse<MfaService.MfaStatus> status(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(mfaService.status(Long.valueOf(jwt.getSubject())));
    }

    @PostMapping("/setup")
    public ApiResponse<MfaService.MfaSetup> setup(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok("Scan this QR code in your authenticator app",
                mfaService.setup(Long.valueOf(jwt.getSubject())));
    }

    @PostMapping("/enable")
    public ApiResponse<MfaService.BackupCodes> enable(@AuthenticationPrincipal Jwt jwt,
                                                      @Valid @RequestBody CodeRequest req) {
        return ApiResponse.ok("2FA enabled. Save your backup codes safely.",
                mfaService.enable(Long.valueOf(jwt.getSubject()), req.code()));
    }

    @PostMapping("/verify-login")
    @RateLimit(RateLimitPolicy.AUTH)
    public ApiResponse<AuthResponse> verifyLogin(@Valid @RequestBody VerifyLoginRequest req) {
        return ApiResponse.ok("Login successful",
                mfaService.verifyLogin(req.challengeToken(), req.code()));
    }

    @PostMapping("/disable")
    public ApiResponse<Void> disable(@AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody DisableMfaRequest req) {
        mfaService.disable(Long.valueOf(jwt.getSubject()), req.password(), req.code());
        return ApiResponse.ok("2FA disabled", null);
    }

    @PostMapping("/backup-codes/regenerate")
    public ApiResponse<MfaService.BackupCodes> regenerate(@AuthenticationPrincipal Jwt jwt,
                                                          @Valid @RequestBody CodeRequest req) {
        return ApiResponse.ok("New backup codes generated",
                mfaService.regenerateBackupCodes(Long.valueOf(jwt.getSubject()), req.code()));
    }
}