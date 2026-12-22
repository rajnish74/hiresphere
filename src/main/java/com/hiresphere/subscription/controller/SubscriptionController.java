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
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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

    @Operation(summary = "Record a failed checkout payment attempt and notify recruiter")
    @PostMapping("/fail")
    public ApiResponse<RazorpayBillingService.PaymentLedgerItem> failPayment(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody RazorpayBillingService.FailPaymentRequest request) {
        return ApiResponse.ok(billingService.markFailed(Long.valueOf(jwt.getSubject()), request));
    }

    @Operation(summary = "List all payment transactions & invoices for the recruiter's workspace")
    @GetMapping("/payments")
    public ApiResponse<List<RazorpayBillingService.PaymentLedgerItem>> listPayments(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(billingService.listCompanyPayments(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Download PDF invoice for a paid subscription transaction")
    @GetMapping("/invoices/{paymentId}/pdf")
    public ResponseEntity<byte[]> downloadInvoice(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long paymentId) {
        var pdf = billingService.generateRecruiterInvoicePdf(Long.valueOf(jwt.getSubject()), paymentId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(pdf.filename()).build().toString())
                .body(pdf.bytes());
    }
}
