package com.hiresphere.oauth;

import com.hiresphere.auth.dto.AuthResponse;
import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth/oauth")
@RequiredArgsConstructor
public class OAuthController {

    private final OAuthService oauthService;

    public record ProvidersResponse(boolean google, boolean github) {}

    public record AuthorizeResponse(String authorizationUrl) {}

    public record ExchangeRequest(
            @NotBlank String provider,
            @NotBlank String code,
            @NotBlank String state
    ) {}

    @GetMapping("/providers")
    public ApiResponse<ProvidersResponse> providers() {
        var map = oauthService.enabledProviders();
        return ApiResponse.ok(
                "Enabled OAuth providers",
                new ProvidersResponse(
                        Boolean.TRUE.equals(map.get("google")),
                        Boolean.TRUE.equals(map.get("github"))
                )
        );
    }

    @GetMapping("/authorize/{provider}")
    public ApiResponse<AuthorizeResponse> authorize(
            @PathVariable String provider,
            @RequestParam(defaultValue = "CANDIDATE") String role) {
        String url = oauthService.buildAuthorizationUrl(provider, role);
        return ApiResponse.ok("Authorization URL generated", new AuthorizeResponse(url));
    }

    @PostMapping("/exchange")
    public ApiResponse<AuthResponse> exchange(@Valid @RequestBody ExchangeRequest request) {
        return ApiResponse.ok(
                "OAuth login successful",
                oauthService.exchangeCode(request.provider(), request.code(), request.state())
        );
    }
}