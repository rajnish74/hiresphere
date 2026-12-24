package com.hiresphere.platform;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class FeatureFlagInterceptor implements HandlerInterceptor {

    private final PlatformFlagService flagService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String path = request.getRequestURI();
        if (path == null) {
            return true;
        }

        // Emergency operational kill-switches
        if ("/api/v1/auth/register".equals(path)) {
            flagService.requireEnabled("REGISTRATION_ENABLED", "New user registration");
        } else if ("/api/v1/recruiter/jobs".equals(path)
                || (path.startsWith("/api/v1/recruiter/jobs/") && path.endsWith("/publish"))) {
            flagService.requireEnabled("JOB_POSTING_ENABLED", "New job posting");
        } else if ("/api/v1/recruiter/subscription/orders".equals(path)) {
            flagService.requireEnabled("BILLING_CHECKOUT_ENABLED", "Subscription checkout");
        }
        // AI feature kill-switches
        else if (path.startsWith("/api/v1/candidates/me/resume-ats")) {
            flagService.requireEnabled("AI_RESUME_SCAN", "ATS Resume PDF Critic");
        } else if (path.startsWith("/api/v1/candidates/me/mock-interviews")) {
            flagService.requireEnabled("AI_MOCK_INTERVIEW", "AI Mock Interview Room");
        } else if (path.contains("/interview-kit")) {
            flagService.requireEnabled("AI_INTERVIEW_KIT", "Dual AI Interview Kit");
        } else if (path.startsWith("/api/v1/recruiter/ai") || path.contains("/generate-description")) {
            flagService.requireEnabled("AI_JD_GENERATOR", "Recruiter AI JD Writer");
        }

        return true;
    }
}
