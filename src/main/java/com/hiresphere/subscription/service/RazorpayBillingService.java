package com.hiresphere.subscription.service;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.subscription.dto.SubscriptionOverviewDto;
import com.hiresphere.subscription.entity.BillingPayment;
import com.hiresphere.subscription.entity.BillingWebhookEvent;
import com.hiresphere.subscription.entity.SubscriptionPlan;
import com.hiresphere.subscription.repository.BillingPaymentRepository;
import com.hiresphere.subscription.repository.BillingWebhookEventRepository;
import com.hiresphere.tenant.TenantGuard;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RazorpayBillingService {

    private final BillingPaymentRepository paymentRepo;
    private final BillingWebhookEventRepository webhookEventRepo;
    private final SubscriptionService subscriptionService;
    private final CompanyService companyService;
    private final TenantGuard tenantGuard;
    private final RazorpaySignatureVerifier verifier;
    private final JsonMapper jsonMapper;

    @Value("${app.billing.razorpay.key-id:}")
    private String keyId;

    @Value("${app.billing.razorpay.key-secret:}")
    private String keySecret;

    @Value("${app.billing.razorpay.webhook-secret:}")
    private String webhookSecret;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public record CreateOrderRequest(@NotBlank String planCode, @NotBlank String billingCycle) {}

    public record CreateOrderResponse(
            String orderId,
            long amountPaise,
            String currency,
            String keyId,
            String planCode,
            String billingCycle,
            boolean simulatedTestMode
    ) {}

    public record VerifyPaymentRequest(
            @NotBlank String razorpayOrderId,
            @NotBlank String razorpayPaymentId,
            @NotBlank String razorpaySignature
    ) {}

    @Transactional
    public CreateOrderResponse createOrder(Long recruiterUserId, String idempotencyKey, CreateOrderRequest req) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");

        SubscriptionPlan plan;
        try {
            plan = SubscriptionPlan.valueOf(req.planCode().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unsupported plan code: " + req.planCode());
        }
        if (plan == SubscriptionPlan.FREE) {
            throw new BadRequestException("Free plan does not require a payment order.");
        }

        String cycle = req.billingCycle().trim().toUpperCase(Locale.ROOT);
        if (!"MONTHLY".equals(cycle) && !"YEARLY".equals(cycle)) {
            throw new BadRequestException("Billing cycle must be MONTHLY or YEARLY.");
        }

        String cleanKey = (idempotencyKey == null || idempotencyKey.isBlank())
                ? "ord_" + UUID.randomUUID()
                : idempotencyKey.trim();

        // Idempotent replay: return existing order if same Idempotency-Key is retried
        var existing = paymentRepo.findByCompanyIdAndIdempotencyKey(company.id(), cleanKey);
        if (existing.isPresent()) {
            BillingPayment p = existing.get();
            return new CreateOrderResponse(
                    p.getRazorpayOrderId(), p.getAmountPaise(), p.getCurrency(),
                    keyId, p.getPlanCode(), p.getBillingCycle(), isSimulated()
            );
        }

        long amountPaise = plan.priceFor(cycle) * 100L;
        String orderId = isSimulated()
                ? "order_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14)
                : createRemoteRazorpayOrder(amountPaise, cleanKey, company.id(), plan.name(), cycle);

        BillingPayment payment = new BillingPayment();
        payment.setCompanyId(company.id());
        payment.setActorUserId(recruiterUserId);
        payment.setIdempotencyKey(cleanKey);
        payment.setPlanCode(plan.name());
        payment.setBillingCycle(cycle);
        payment.setAmountPaise(amountPaise);
        payment.setCurrency("INR");
        payment.setRazorpayOrderId(orderId);
        payment.setStatus("CREATED");
        paymentRepo.save(payment);

        return new CreateOrderResponse(orderId, amountPaise, "INR", keyId, plan.name(), cycle, isSimulated());
    }

    @Transactional
    public SubscriptionOverviewDto verifyAndActivate(Long recruiterUserId, VerifyPaymentRequest req) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");

        BillingPayment payment = paymentRepo.findByRazorpayOrderId(req.razorpayOrderId().trim())
                .orElseThrow(() -> new BadRequestException("Unknown payment order."));

        if (!payment.getCompanyId().equals(company.id())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Order does not belong to your workspace.");
        }

        // Idempotent: if already PAID, just return current overview
        if ("PAID".equals(payment.getStatus())) {
            return subscriptionService.getOverview(recruiterUserId);
        }

        if (!isSimulated()) {
            boolean valid = verifier.verifyCheckoutSignature(
                    req.razorpayOrderId(), req.razorpayPaymentId(), req.razorpaySignature(), keySecret);
            if (!valid) {
                throw new AppException(HttpStatus.BAD_REQUEST, "Invalid Razorpay payment signature.");
            }
        }

        markPaidAndActivate(payment, req.razorpayPaymentId().trim());
        return subscriptionService.getOverview(recruiterUserId);
    }

    @Transactional
    public String handleWebhook(String rawBody, String signature, String eventId) {
        if (!verifier.verifyWebhookSignature(rawBody, signature, webhookSecret)) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay webhook signature.");
        }

        String cleanEventId = (eventId == null || eventId.isBlank())
                ? verifier.hmacSha256Hex(rawBody, "evt")
                : eventId.trim();

        // Strict idempotency: ignore duplicate webhook deliveries
        if (webhookEventRepo.existsByEventId(cleanEventId)) {
            log.info("Ignoring duplicate Razorpay webhook event {}", cleanEventId);
            return "already_processed";
        }

        JsonNode root = jsonMapper.readTree(rawBody);
        String eventType = root.path("event").asString("");
        JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
        String orderId = paymentEntity.path("order_id").asString("");
        String paymentId = paymentEntity.path("id").asString("");

        BillingWebhookEvent logRow = new BillingWebhookEvent();
        logRow.setEventId(cleanEventId);
        logRow.setEventType(eventType);
        logRow.setOrderId(orderId.isEmpty() ? null : orderId);
        logRow.setPaymentId(paymentId.isEmpty() ? null : paymentId);
        webhookEventRepo.save(logRow);

        if (("payment.captured".equals(eventType) || "order.paid".equals(eventType)) && !orderId.isEmpty()) {
            paymentRepo.findByRazorpayOrderId(orderId).ifPresent(p -> {
                if (!"PAID".equals(p.getStatus())) {
                    markPaidAndActivate(p, paymentId.isEmpty() ? "wh_" + cleanEventId : paymentId);
                }
            });
        }

        return "processed";
    }

    private void markPaidAndActivate(BillingPayment payment, String razorpayPaymentId) {
        payment.setStatus("PAID");
        payment.setRazorpayPaymentId(razorpayPaymentId);
        payment.setPaidAt(Instant.now());
        paymentRepo.save(payment);

        subscriptionService.activatePaidPlan(
                payment.getCompanyId(),
                payment.getActorUserId(),
                SubscriptionPlan.valueOf(payment.getPlanCode()),
                payment.getBillingCycle(),
                razorpayPaymentId
        );
    }

    private boolean isSimulated() {
        return keyId == null || keyId.isBlank() || keySecret == null || keySecret.isBlank();
    }

    private String createRemoteRazorpayOrder(long amountPaise, String receipt, Long companyId, String plan, String cycle) {
        try {
            String body = jsonMapper.writeValueAsString(Map.of(
                    "amount", amountPaise,
                    "currency", "INR",
                    "receipt", receipt.length() > 40 ? receipt.substring(0, 40) : receipt,
                    "notes", Map.of("companyId", String.valueOf(companyId), "plan", plan, "cycle", cycle)
            ));
            String auth = Base64.getEncoder().encodeToString((keyId + ":" + keySecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.razorpay.com/v1/orders"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + auth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("Razorpay order creation failed ({}): {}", response.statusCode(), response.body());
                throw new AppException(HttpStatus.BAD_GATEWAY, "Payment gateway rejected order creation.");
            }
            return jsonMapper.readTree(response.body()).path("id").asString();
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Could not reach Razorpay API: " + e.getMessage());
        }
    }
}
