package com.hiresphere.team;

import com.hiresphere.common.exception.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class WorkspaceRbacInterceptor implements HandlerInterceptor {

    private final WorkspaceAccessGuard accessGuard;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String method = request.getMethod();
        if ("GET".equalsIgnoreCase(method) || "OPTIONS".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method)) {
            return true;
        }

        String path = request.getRequestURI();
        boolean isRestrictedWrite =
                path.startsWith("/api/v1/recruiter/jobs")
                        || path.startsWith("/api/v1/recruiter/bulk")
                        || path.matches("^/api/v1/recruiter/applications/\\d+/status$")
                        || path.matches("^/api/v1/recruiter/applications/\\d+/offer(/.*)?$");

        if (!isRestrictedWrite) {
            return true;
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            Long userId = Long.parseLong(jwt.getSubject());
            if (accessGuard.resolveRole(userId) == CompanyMemberRole.INTERVIEWER) {
                throw new AppException(
                        HttpStatus.FORBIDDEN,
                        "Technical Interviewers cannot perform this action. Ask a Hiring Manager or Workspace Owner."
                );
            }
        }
        return true;
    }
}