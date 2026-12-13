package com.hiresphere.referral.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import com.hiresphere.referral.dto.ClaimReferralRequest;
import com.hiresphere.referral.dto.ClaimResultDto;
import com.hiresphere.referral.dto.CompanyReferralDto;
import com.hiresphere.referral.dto.CreateReferralRequest;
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

import java.util.List;

@Tag(name = "Referrals", description = "Company-scoped recruiter referrals and candidate claiming")
@RestController
@RequestMapping("/api/v1/referrals")
@RequiredArgsConstructor
public class ReferralController {

    private final ReferralService referralService;

    @Operation(summary = "List all referrals for my company's jobs")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @GetMapping("/company")
    public ApiResponse<List<CompanyReferralDto>> companyReferrals(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(referralService.listForCompany(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Create an official referral for one of my company's jobs")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @RateLimit(RateLimitPolicy.WRITE)
    @PostMapping
    public ApiResponse<ReferralItemDto> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReferralRequest req) {
        return ApiResponse.ok(referralService.create(Long.valueOf(jwt.getSubject()), req));
    }

    @Operation(summary = "Mark a company referral as HIRED")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    @RateLimit(RateLimitPolicy.WRITE)
    @PatchMapping("/{id}/hire")
    public ApiResponse<CompanyReferralDto> markHired(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return ApiResponse.ok(referralService.markHired(Long.valueOf(jwt.getSubject()), id));
    }

    @Operation(summary = "Claim a referral code as a candidate")
    @PreAuthorize("hasRole('CANDIDATE')")
    @RateLimit(RateLimitPolicy.WRITE)
    @PostMapping("/claim")
    public ApiResponse<ClaimResultDto> claim(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ClaimReferralRequest req) {
        return ApiResponse.ok(referralService.claim(Long.valueOf(jwt.getSubject()), req.referralCode()));
    }
}