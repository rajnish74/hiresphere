package com.hiresphere.auth.dto;

import com.hiresphere.user.dto.UserResponse;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserResponse user,
        boolean mfaRequired,
        String mfaChallengeToken) {

    public AuthResponse(String accessToken, String refreshToken, String tokenType,
                        long expiresInSeconds, UserResponse user) {
        this(accessToken, refreshToken, tokenType, expiresInSeconds, user, false, null);
    }

    public static AuthResponse mfaChallenge(String challengeToken) {
        return new AuthResponse(null, null, null, 0, null, true, challengeToken);
    }
}