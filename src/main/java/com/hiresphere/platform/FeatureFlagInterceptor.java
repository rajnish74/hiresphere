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

        if (path.startsWith("/api/v1/candidates/me/resume-ats")) {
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
