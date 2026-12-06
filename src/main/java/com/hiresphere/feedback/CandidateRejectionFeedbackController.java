package com.hiresphere.feedback;

import com.hiresphere.common.dto.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/candidate/applications")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateRejectionFeedbackController {

    private final RejectionFeedbackService feedbackService;

    @GetMapping("/{applicationId}/rejection-insights")
    public ApiResponse<RejectionFeedbackService.RejectionInsightsResponse> getInsights(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(
                "Rejection insights loaded",
                feedbackService.getInsights(userId, applicationId)
        );
    }
}