package com.hiresphere.tenant;

import com.hiresphere.recruiter.service.CompanyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class TenantContextInterceptor implements HandlerInterceptor {

    private final CompanyService companyService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            Long userId = parseLongSafe(jwt.getSubject());
            String role = jwt.getClaimAsString("role");
            Long companyId = null;

            if (userId != null && ("RECRUITER".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role))) {
                try {
                    companyId = companyService.getOwnCompanySummary(userId).id();
                } catch (Exception ignored) {
                    // User may not have created a company yet
                }
            }

            TenantContext.set(userId, companyId, role);
            if (userId != null) {
                MDC.put("userId", String.valueOf(userId));
            }
            if (companyId != null) {
                MDC.put("tenantId", String.valueOf(companyId));
                response.setHeader("X-Tenant-Scope", "TENANT-" + companyId);
            }
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        TenantContext.clear();
        MDC.remove("tenantId");
        MDC.remove("userId");
    }

    private Long parseLongSafe(String raw) {
        try {
            return raw == null ? null : Long.valueOf(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}