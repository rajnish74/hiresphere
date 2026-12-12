package com.hiresphere.referral.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import com.hiresphere.referral.dto.ClaimReferralRequest;
import com.hiresphere.referral.dto.ClaimResultDto;
import com.hiresphere.referral.dto.CreateReferralRequest;
import com.hiresphere.referral.dto.ReferralDashboardDto;
import com.hiresphere.referral.dto.ReferralItemDto;
import com.hiresphere.referral.service.ReferralService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Referrals", description = "Candidate referral links and tracking")
@RestController
@RequestMapping("/api/v1/referrals")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class ReferralController {

    private final ReferralService referralService;

    @Operation(summary = "List my sent referrals and status counts")
    @GetMapping("/me")
    public ApiResponse<ReferralDashboardDto> myReferrals(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(referralService.listMine(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Create a referral invite for a friend on a job")
    @RateLimit(RateLimitPolicy.WRITE)
    @PostMapping
    public ApiResponse<ReferralItemDto> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReferralRequest req) {
        return ApiResponse.ok(referralService.create(Long.valueOf(jwt.getSubject()), req));
    }

    @Operation(summary = "Claim a referral code to unlock fast-track application")
    @RateLimit(RateLimitPolicy.WRITE)
    @PostMapping("/claim")
    public ApiResponse<ClaimResultDto> claim(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ClaimReferralRequest req) {
        return ApiResponse.ok(referralService.claim(Long.valueOf(jwt.getSubject()), req.referralCode()));
    }
}