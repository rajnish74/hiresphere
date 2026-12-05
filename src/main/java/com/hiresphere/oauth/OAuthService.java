package com.hiresphere.oauth;

import com.hiresphere.auth.dto.AuthResponse;
import com.hiresphere.auth.service.JwtService;
import com.hiresphere.auth.service.RefreshTokenService;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.user.dto.UserResponse;
import com.hiresphere.user.entity.Role;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OAuthService {

    private final OAuthProperties props;
    private final OAuthStateStore stateStore;
    private final OAuthProviderClient providerClient;
    private final UserOAuthAccountRepository oauthAccountRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    public Map<String, Boolean> enabledProviders() {
        return Map.of(
                "google", props.getGoogle().isEnabled(),
                "github", props.getGithub().isEnabled()
        );
    }

    public String buildAuthorizationUrl(String providerRaw, String requestedRole) {
        String provider = normalizeProvider(providerRaw);
        Role role = resolveSafeRole(requestedRole);
        String state = stateStore.create(provider, role.name());
        String redirectUri = callbackUriFor(provider);

        if ("GOOGLE".equals(provider)) {
            if (!props.getGoogle().isEnabled()) {
                throw new BadRequestException("Google login is not configured on this server");
            }
            return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                    .queryParam("client_id", props.getGoogle().getClientId())
                    .queryParam("redirect_uri", redirectUri)
                    .queryParam("response_type", "code")
                    .queryParam("scope", "openid email profile")
                    .queryParam("state", state)
                    .queryParam("prompt", "select_account")
                    .build()
                    .encode()
                    .toUriString();
        }

        if (!props.getGithub().isEnabled()) {
            throw new BadRequestException("GitHub login is not configured on this server");
        }
        return UriComponentsBuilder.fromUriString("https://github.com/login/oauth/authorize")
                .queryParam("client_id", props.getGithub().getClientId())
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", "read:user user:email")
                .queryParam("state", state)
                .build()
                .encode()
                .toUriString();
    }

    @Transactional
    public AuthResponse exchangeCode(String providerRaw, String code, String state) {
        String provider = normalizeProvider(providerRaw);
        if (code == null || code.isBlank()) {
            throw new BadRequestException("Missing authorization code");
        }

        OAuthStateStore.StatePayload payload = stateStore.consume(state)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "OAuth session expired. Please try again."));

        if (!provider.equals(payload.provider())) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "OAuth provider mismatch");
        }

        String redirectUri = callbackUriFor(provider);
        OAuthProviderClient.OAuthProfile profile = "GOOGLE".equals(provider)
                ? providerClient.fetchGoogleProfile(code, redirectUri, props.getGoogle())
                : providerClient.fetchGithubProfile(code, redirectUri, props.getGithub());

        User user = resolveOrCreateUser(profile, resolveSafeRole(payload.role()));
        if (!user.isEnabled()) {
            throw new AppException(HttpStatus.FORBIDDEN, "Account is disabled");
        }

        Instant now = Instant.now();
        userRepository.touchLastLogin(user.getId(), now, now.minus(Duration.ofMinutes(5)));

        String refreshToken = refreshTokenService.issueNewFamily(user.getId());
        return new AuthResponse(
                jwtService.generateAccessToken(user),
                refreshToken,
                "Bearer",
                jwtService.accessTokenTtlSeconds(),
                UserResponse.from(user)
        );
    }

    private User resolveOrCreateUser(OAuthProviderClient.OAuthProfile profile, Role signupRole) {
        return oauthAccountRepository.findByProviderAndProviderUserId(profile.provider(), profile.providerUserId())
                .flatMap(link -> userRepository.findById(link.getUserId()))
                .orElseGet(() -> {
                    User user = userRepository.findByEmail(profile.email()).orElseGet(() -> {
                        User created = new User();
                        created.setFullName(truncate(profile.fullName(), 100));
                        created.setEmail(profile.email());
                        created.setPasswordHash(passwordEncoder.encode("oauth-" + UUID.randomUUID()));
                        created.setRole(signupRole);
                        created.setEmailVerified(true);
                        return userRepository.save(created);
                    });

                    if (!user.isEmailVerified()) {
                        user.setEmailVerified(true);
                        userRepository.save(user);
                    }

                    UserOAuthAccount link = new UserOAuthAccount();
                    link.setUserId(user.getId());
                    link.setProvider(profile.provider());
                    link.setProviderUserId(profile.providerUserId());
                    link.setProviderEmail(profile.email());
                    link.setProviderUsername(profile.username());
                    link.setAvatarUrl(profile.avatarUrl());
                    oauthAccountRepository.save(link);

                    return user;
                });
    }

    private String callbackUriFor(String provider) {
        return props.getFrontendCallbackUrl() + "/" + provider.toLowerCase();
    }

    private String normalizeProvider(String provider) {
        if (provider == null) throw new BadRequestException("Provider is required");
        String p = provider.trim().toUpperCase();
        if (!"GOOGLE".equals(p) && !"GITHUB".equals(p)) {
            throw new BadRequestException("Unsupported OAuth provider: " + provider);
        }
        return p;
    }

    private Role resolveSafeRole(String role) {
        if ("RECRUITER".equalsIgnoreCase(role)) return Role.RECRUITER;
        return Role.CANDIDATE; // Never allow ADMIN via OAuth signup
    }

    private String truncate(String s, int max) {
        if (s == null) return "HireSphere User";
        String trimmed = s.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }
}