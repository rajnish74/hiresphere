package com.hiresphere.brand.controller;

import com.hiresphere.brand.dto.*;
import com.hiresphere.brand.service.CareerPageAiService;
import com.hiresphere.brand.service.CareerPageService;
import com.hiresphere.brand.service.CompanyReviewService;
import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recruiter")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterBrandController {

    private final CareerPageService careerPageService;
    private final CareerPageAiService careerPageAiService;
    private final CompanyReviewService reviewService;

    @GetMapping("/career-page")
    public ApiResponse<CareerPageDto> getCareerPage(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Career page loaded", careerPageService.getOrInitForRecruiter(userId));
    }

    @PutMapping("/career-page")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<CareerPageDto> saveCareerPage(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateCareerPageRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Career page saved", careerPageService.updateForRecruiter(userId, request));
    }

    @PostMapping("/career-page/ai-draft")
    @RateLimit(RateLimitPolicy.AI)
    public ApiResponse<AiCareerPageDraftDto> generateAiDraft(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("AI career page draft generated", careerPageAiService.generateDraft(userId));
    }

    @GetMapping("/reviews")
    public ApiResponse<List<CompanyReviewDto>> listCompanyReviews(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Company reviews loaded", reviewService.listForRecruiter(userId));
    }

    @PostMapping("/reviews/{reviewId}/reply")
    @RateLimit(RateLimitPolicy.WRITE)
    public ApiResponse<CompanyReviewDto> replyToReview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long reviewId,
            @Valid @RequestBody ReplyReviewRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Official reply posted", reviewService.replyAsRecruiter(userId, reviewId, request));
    }
}