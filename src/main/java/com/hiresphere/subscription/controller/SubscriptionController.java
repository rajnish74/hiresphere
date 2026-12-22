package com.hiresphere.subscription.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.subscription.dto.ChangePlanRequest;
import com.hiresphere.subscription.dto.SubscriptionOverviewDto;
import com.hiresphere.subscription.service.RazorpayBillingService;
import com.hiresphere.subscription.service.SubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Subscriptions & Billing", description = "Workspace SaaS plans, quota limits & test-mode billing")
@RestController
@RequestMapping("/api/v1/recruiter/subscription")
@PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
@RequiredArgsConstructor
public class SubscriptionController {

    private final SubscriptionService service;
    private final RazorpayBillingService billingService;

    @Operation(summary = "Get active workspace plan, quotas, usage counts & billing history")
    @GetMapping
    public ApiResponse<SubscriptionOverviewDto> getOverview(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(service.getOverview(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Switch workspace subscription plan (Test Mode)")
    @PostMapping("/change")
    public ApiResponse<SubscriptionOverviewDto> changePlan(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePlanRequest request) {
        return ApiResponse.ok(service.changePlan(Long.valueOf(jwt.getSubject()), request));
    }

    @Operation(summary = "Create an idempotent Razorpay test-mode order for a paid plan")
    @PostMapping("/orders")
    public ApiResponse<RazorpayBillingService.CreateOrderResponse> createOrder(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody RazorpayBillingService.CreateOrderRequest request) {
        return ApiResponse.ok(billingService.createOrder(Long.valueOf(jwt.getSubject()), idempotencyKey, request));
    }

    @Operation(summary = "Verify Razorpay checkout signature and activate paid plan")
    @PostMapping("/verify")
    public ApiResponse<SubscriptionOverviewDto> verifyPayment(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RazorpayBillingService.VerifyPaymentRequest request) {
        return ApiResponse.ok(billingService.verifyAndActivate(Long.valueOf(jwt.getSubject()), request));
    }

}