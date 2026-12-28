package com.hiresphere.auth.service;

import com.hiresphere.auth.dto.AuthResponse;
import com.hiresphere.auth.dto.LoginRequest;
import com.hiresphere.auth.dto.RegisterRequest;
import com.hiresphere.auth.mfa.MfaChallengeStore;
import com.hiresphere.auth.mfa.UserMfa;
import com.hiresphere.auth.mfa.UserMfaRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.DuplicateResourceException;
import com.hiresphere.user.dto.UserResponse;
import com.hiresphere.user.entity.Role;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.event.SessionsInvalidatedEvent;
import com.hiresphere.user.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hiresphere.admin.entity.AuditAction;
import com.hiresphere.admin.entity.AuditTargetType;
import com.hiresphere.admin.service.AuditService;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Duration LAST_LOGIN_THROTTLE = Duration.ofMinutes(5);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final LoginAttemptService loginAttemptService;
    private final EmailVerificationService emailVerificationService;
    private final UserMfaRepository userMfaRepository;
    private final MfaChallengeStore mfaChallengeStore;
    private final ApplicationEventPublisher events;

    @Autowired(required = false)
    private AuditService auditService;

    private String dummyHash;

    @PostConstruct
    void initDummyHash() {
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing-defense");
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (req.role() == Role.ADMIN) {
            throw new BadRequestException("Cannot register with this role");
        }
        String email = normalize(req.email());
        PasswordPolicy.require(req.password(), email);
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already registered");
        }

        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(req.role());
        userRepository.save(user);

        emailVerificationService.sendVerification(user);
        return buildResponse(user, refreshTokenService.issueNewFamily(user.getId()));
    }

    @Transactional
    public AuthResponse login(LoginRequest req, String clientIp) {
        String email = normalize(req.email());
        String key = clientIp + "|" + email;
        loginAttemptService.checkNotBlocked(key);

        User user = userRepository.findByEmail(email).orElse(null);

        String hashToCheck = (user != null) ? user.getPasswordHash() : dummyHash;
        boolean passwordOk = passwordEncoder.matches(req.password(), hashToCheck);

        if (user == null || !passwordOk) {
            loginAttemptService.recordFailure(key);
            if (user != null && auditService != null) {
                auditService.recordIndependent(user.getId(), AuditAction.USER_LOGIN_FAILED,
                        AuditTargetType.USER, user.getId(), "Failed login from IP " + clientIp);
            }
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }
        if (!user.isEnabled()) {
            throw new AppException(HttpStatus.FORBIDDEN, "Account is disabled");
        }

        loginAttemptService.reset(key);

        boolean mfaEnabled = userMfaRepository.findById(user.getId())
                .map(UserMfa::isEnabled)
                .orElse(false);
        if (mfaEnabled) {
            return AuthResponse.mfaChallenge(mfaChallengeStore.create(user.getId()));
        }

        Instant now = Instant.now();
        userRepository.touchLastLogin(user.getId(), now, now.minus(LAST_LOGIN_THROTTLE));
        if (auditService != null) {
            auditService.recordIndependent(user.getId(), AuditAction.USER_LOGIN,
                    AuditTargetType.USER, user.getId(), "Signed in (" + user.getRole() + ") from IP " + clientIp);
        }

        return buildResponse(user, refreshTokenService.issueNewFamily(user.getId()));
    }

    @Transactional
    public AuthResponse issueSessionForUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "User not found"));
        if (!user.isEnabled()) {
            throw new AppException(HttpStatus.FORBIDDEN, "Account is disabled");
        }
        Instant now = Instant.now();
        userRepository.touchLastLogin(user.getId(), now, now.minus(LAST_LOGIN_THROTTLE));
        return buildResponse(user, refreshTokenService.issueNewFamily(user.getId()));
    }

    public AuthResponse refresh(String rawRefreshToken) {
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);

        User user = userRepository.findById(rotation.userId())
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "Invalid or expired refresh token"));
        if (!user.isEnabled()) {
            refreshTokenService.revokeAllForUser(user.getId());
            throw new AppException(HttpStatus.FORBIDDEN, "Account is disabled");
        }
        return buildResponse(user, rotation.refreshToken());
    }

    public void recordLogoutAudit(Long userId, String clientIp) {
        if (userId != null && auditService != null) {
            auditService.recordIndependent(userId, AuditAction.USER_LOGOUT,
                    AuditTargetType.USER, userId, "Signed out from IP " + clientIp);
        }
    }

    public void logout(String rawRefreshToken) {
        refreshTokenService.revoke(rawRefreshToken);
    }

    @Transactional
    public void logoutAll(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.UNAUTHORIZED, "User not found"));
        user.invalidateSessions();
        refreshTokenService.revokeAllForUser(userId);
        events.publishEvent(new SessionsInvalidatedEvent(userId));
        if (auditService != null) {
            auditService.recordIndependent(userId, AuditAction.USER_LOGOUT,
                    AuditTargetType.USER, userId, "Signed out from all devices");
        }
    }

    private AuthResponse buildResponse(User user, String refreshToken) {
        return new AuthResponse(jwtService.generateAccessToken(user), refreshToken, "Bearer",
                jwtService.accessTokenTtlSeconds(), UserResponse.from(user));
    }

    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}