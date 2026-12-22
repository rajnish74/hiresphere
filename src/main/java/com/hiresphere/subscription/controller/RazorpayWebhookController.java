package com.hiresphere.subscription.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.subscription.service.RazorpayBillingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhooks/razorpay")
@RequiredArgsConstructor
public class RazorpayWebhookController {

    private final RazorpayBillingService billingService;

    public record WebhookAck(String status) {}

    @PostMapping
    public ApiResponse<WebhookAck> receive(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId) {
        String status = billingService.handleWebhook(rawBody, signature, eventId);
        return ApiResponse.ok(new WebhookAck(status));
    }
}
