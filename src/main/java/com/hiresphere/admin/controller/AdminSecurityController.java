package com.hiresphere.admin.controller;

import com.hiresphere.admin.entity.AuditAction;
import com.hiresphere.admin.entity.AuditTargetType;
import com.hiresphere.admin.service.AuditService;
import com.hiresphere.auth.service.RefreshTokenService;
import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.user.entity.Role;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.event.SessionsInvalidatedEvent;
import com.hiresphere.user.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin Security Controls", description = "Force logout compromised users & monitor security health")
@RestController
@RequestMapping("/api/v1/admin/security")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminSecurityController {

    private final UserRepository userRepo;
    private final RefreshTokenService refreshTokenService;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;

    public record SecuritySummary(
            long totalUsers,
            long blockedUsers,
            long unverifiedEmails,
            long activeRefreshTokens
    ) {}

    public record ForceLogoutResponse(Long userId, String email, int newTokenVersion) {}

    @Operation(summary = "Platform security overview KPIs")
    @GetMapping("/summary")
    public ApiResponse<SecuritySummary> getSummary() {
        long totalUsers = userRepo.count();
        long blockedUsers = userRepo.countByEnabledFalse();
        long unverifiedEmails = userRepo.countByEmailVerifiedFalse();
        Long activeTokens = jdbc.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE revoked_at IS NULL AND expires_at > now()",
                Long.class);
        return ApiResponse.ok(new SecuritySummary(
                totalUsers,
                blockedUsers,
                unverifiedEmails,
                activeTokens == null ? 0L : activeTokens
        ));
    }

    @Operation(summary = "Force logout a user from all active devices immediately")
    @PostMapping("/users/{userId}/force-logout")
    @Transactional
    public ApiResponse<ForceLogoutResponse> forceLogout(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long userId) {
        Long adminId = Long.valueOf(jwt.getSubject());
        if (adminId.equals(userId)) {
            throw new AppException(HttpStatus.BAD_REQUEST, "You cannot force-logout your own admin session.");
        }

        User user = userRepo.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found."));

        if (user.getRole() == Role.ADMIN) {
            throw new AppException(HttpStatus.FORBIDDEN, "Cannot force-logout another platform admin.");
        }

        user.invalidateSessions();
        userRepo.save(user);
        refreshTokenService.revokeAllForUser(userId);
        eventPublisher.publishEvent(new SessionsInvalidatedEvent(userId));

        auditService.record(
                adminId,
                AuditAction.USER_FORCE_LOGOUT,
                AuditTargetType.USER,
                user.getId(),
                "Revoked all active sessions for " + user.getEmail() + " (tokenVersion=" + user.getTokenVersion() + ")"
        );

        return ApiResponse.ok(
                "All active sessions revoked for " + user.getEmail(),
                new ForceLogoutResponse(user.getId(), user.getEmail(), user.getTokenVersion())
        );
    }
}
