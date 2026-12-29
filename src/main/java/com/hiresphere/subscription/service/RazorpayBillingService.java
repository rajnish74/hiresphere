package com.hiresphere.subscription.service;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.notification.service.EmailService;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.subscription.dto.SubscriptionOverviewDto;
import com.hiresphere.subscription.entity.BillingPayment;
import com.hiresphere.subscription.entity.BillingWebhookEvent;
import com.hiresphere.subscription.entity.SubscriptionPlan;
import com.hiresphere.subscription.repository.BillingPaymentRepository;
import com.hiresphere.subscription.repository.BillingWebhookEventRepository;
import com.hiresphere.tenant.TenantGuard;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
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
import java.text.NumberFormat;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RazorpayBillingService {

    @Value("${app.billing.allow-simulated:false}")
    private boolean allowSimulated;

    private final BillingPaymentRepository paymentRepo;
    private final BillingWebhookEventRepository webhookEventRepo;
    private final SubscriptionService subscriptionService;
    private final CompanyService companyService;
    private final CompanyRepository companyRepo;
    private final UserRepository userRepo;
    private final EmailService emailService;
    private final InvoicePdfGenerator invoicePdfGenerator;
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
            boolean simulatedTestMode,
            boolean alreadyCovered,
            long creditAppliedPaise
    ) {}


    public record VerifyPaymentRequest(
            @NotBlank String razorpayOrderId,
            @NotBlank String razorpayPaymentId,
            @NotBlank String razorpaySignature
    ) {}

    public record FailPaymentRequest(
            @NotBlank String razorpayOrderId,
            String reason
    ) {}

    public record PaymentLedgerItem(
            Long id,
            String invoiceNumber,
            Long companyId,
            String companyName,
            String planCode,
            String billingCycle,
            long amountInr,
            String currency,
            String razorpayOrderId,
            String razorpayPaymentId,
            String status,
            Instant createdAt,
            Instant paidAt
    ) {}

    public record InvoicePdfResult(String filename, byte[] bytes) {}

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

        long fullAmountPaise = plan.priceFor(cycle) * 100L;
        long activeCreditPaise = computeActivePaidCreditPaise(company.id());
        long creditAppliedPaise = Math.min(activeCreditPaise, fullAmountPaise);
        long payablePaise = Math.max(0L, fullAmountPaise - creditAppliedPaise);

        // Already paid for this tier (or higher) in the current active cycle -> restore at Rs 0!
        if (payablePaise == 0L) {
            subscriptionService.activatePaidPlan(
                    company.id(),
                    recruiterUserId,
                    plan,
                    cycle,
                    "active_cycle_credit"
            );
            return new CreateOrderResponse(
                    "credit_restored", 0L, "INR", keyId, plan.name(), cycle,
                    isSimulated(), true, creditAppliedPaise
            );
        }

        String cleanKey = (idempotencyKey == null || idempotencyKey.isBlank())
                ? "ord_" + UUID.randomUUID()
                : idempotencyKey.trim();

        var existing = paymentRepo.findByCompanyIdAndIdempotencyKey(company.id(), cleanKey);
        if (existing.isPresent()) {
            BillingPayment p = existing.get();
            return new CreateOrderResponse(
                    p.getRazorpayOrderId(), p.getAmountPaise(), p.getCurrency(),
                    keyId, p.getPlanCode(), p.getBillingCycle(), isSimulated(), false, creditAppliedPaise
            );
        }

        if (isSimulated() && !allowSimulated) {
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE, "Payments are not configured on this server.");
        }
        String orderId = isSimulated()
                ? "order_test_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14)
                : createRemoteRazorpayOrder(payablePaise, cleanKey, company.id(), plan.name(), cycle);

        BillingPayment payment = new BillingPayment();
        payment.setCompanyId(company.id());
        payment.setActorUserId(recruiterUserId);
        payment.setIdempotencyKey(cleanKey);
        payment.setPlanCode(plan.name());
        payment.setBillingCycle(cycle);
        payment.setAmountPaise(payablePaise);
        payment.setCurrency("INR");
        payment.setRazorpayOrderId(orderId);
        payment.setStatus("CREATED");
        paymentRepo.save(payment);

        return new CreateOrderResponse(
                orderId, payablePaise, "INR", keyId, plan.name(), cycle,
                isSimulated(), false, creditAppliedPaise
        );
    }

    private long computeActivePaidCreditPaise(Long companyId) {
        Instant now = Instant.now();
        return paymentRepo.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .filter(p -> "PAID".equals(p.getStatus()) && p.getPaidAt() != null)
                .filter(p -> {
                    long windowDays = "YEARLY".equalsIgnoreCase(p.getBillingCycle()) ? 365L : 30L;
                    return p.getPaidAt().plus(windowDays, ChronoUnit.DAYS).isAfter(now);
                })
                .mapToLong(BillingPayment::getAmountPaise)
                .sum();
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

        if ("PAID".equals(payment.getStatus())) {
            return subscriptionService.getOverview(recruiterUserId);
        }

        if (isSimulated() && !allowSimulated) {
            throw new AppException(HttpStatus.SERVICE_UNAVAILABLE, "Payments are not configured on this server.");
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
    public PaymentLedgerItem markFailed(Long recruiterUserId, FailPaymentRequest req) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");

        BillingPayment payment = paymentRepo.findByRazorpayOrderId(req.razorpayOrderId().trim())
                .orElseThrow(() -> new BadRequestException("Unknown payment order."));

        if (!payment.getCompanyId().equals(company.id())) {
            throw new AppException(HttpStatus.FORBIDDEN, "Order does not belong to your workspace.");
        }

        if (!"PAID".equals(payment.getStatus()) && !"FAILED".equals(payment.getStatus())) {
            payment.setStatus("FAILED");
            paymentRepo.save(payment);
            sendPaymentEmail(payment, false, req.reason());
        }

        return toLedgerItem(payment, company.name());
    }

    @Transactional(readOnly = true)
    public List<PaymentLedgerItem> listCompanyPayments(Long recruiterUserId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");
        return paymentRepo.findByCompanyIdOrderByCreatedAtDesc(company.id()).stream()
                .map(p -> toLedgerItem(p, company.name()))
                .toList();
    }

    @Transactional(readOnly = true)
    public InvoicePdfResult generateRecruiterInvoicePdf(Long recruiterUserId, Long paymentId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "COMPANY_SUBSCRIPTION");

        BillingPayment payment = paymentRepo.findByIdAndCompanyId(paymentId, company.id())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Invoice not found."));

        if (!"PAID".equals(payment.getStatus())) {
            throw new BadRequestException("Invoice PDF is available only for PAID transactions.");
        }

        String email = userRepo.findById(payment.getActorUserId())
                .map(User::getEmail)
                .orElse("recruiter@hiresphere.local");

        byte[] bytes = invoicePdfGenerator.generate(payment, company.name(), email);
        return new InvoicePdfResult(invoicePdfGenerator.invoiceNumber(payment) + ".pdf", bytes);
    }

    @Transactional(readOnly = true)
    public InvoicePdfResult generateAdminInvoicePdf(Long paymentId) {
        BillingPayment payment = paymentRepo.findById(paymentId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Payment record not found."));

        String companyName = companyRepo.findById(payment.getCompanyId())
                .map(Company::getName)
                .orElse("Company #" + payment.getCompanyId());
        String email = userRepo.findById(payment.getActorUserId())
                .map(User::getEmail)
                .orElse("recruiter@hiresphere.local");

        byte[] bytes = invoicePdfGenerator.generate(payment, companyName, email);
        return new InvoicePdfResult(invoicePdfGenerator.invoiceNumber(payment) + ".pdf", bytes);
    }

    public PaymentLedgerItem toLedgerItem(BillingPayment p, String companyName) {
        return new PaymentLedgerItem(
                p.getId(),
                invoicePdfGenerator != null ? invoicePdfGenerator.invoiceNumber(p) : "HS-INV-" + p.getId(),
                p.getCompanyId(),
                companyName,
                p.getPlanCode(),
                p.getBillingCycle(),
                p.getAmountPaise() / 100L,
                p.getCurrency(),
                p.getRazorpayOrderId(),
                p.getRazorpayPaymentId(),
                p.getStatus(),
                p.getCreatedAt(),
                p.getPaidAt()
        );
    }

    @Transactional
    public String handleWebhook(String rawBody, String signature, String eventId) {
        if (!verifier.verifyWebhookSignature(rawBody, signature, webhookSecret)) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "Invalid Razorpay webhook signature.");
        }

        String cleanEventId = (eventId == null || eventId.isBlank())
                ? verifier.hmacSha256Hex(rawBody, "evt")
                : eventId.trim();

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
        } else if ("payment.failed".equals(eventType) && !orderId.isEmpty()) {
            paymentRepo.findByRazorpayOrderId(orderId).ifPresent(p -> {
                if (!"PAID".equals(p.getStatus()) && !"FAILED".equals(p.getStatus())) {
                    p.setStatus("FAILED");
                    paymentRepo.save(p);
                    sendPaymentEmail(p, false, "Gateway reported payment failure");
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

        sendPaymentEmail(payment, true, null);
    }

    private void sendPaymentEmail(BillingPayment payment, boolean paid, String failureReason) {
        if (emailService == null || userRepo == null || companyRepo == null) {
            return;
        }
        try {
            User user = userRepo.findById(payment.getActorUserId()).orElse(null);
            if (user == null || user.getEmail() == null || user.getEmail().isBlank()) {
                return;
            }
            String companyName = companyRepo.findById(payment.getCompanyId())
                    .map(Company::getName)
                    .orElse("Your Workspace");
            String invNo = invoicePdfGenerator != null
                    ? invoicePdfGenerator.invoiceNumber(payment)
                    : "HS-INV-" + payment.getId();
            long amountInr = payment.getAmountPaise() / 100L;
            String formattedAmount = "INR " + NumberFormat.getNumberInstance(Locale.US).format(amountInr);

            Map<String, Object> model = new HashMap<>();
            model.put("headerBg", paid ? "#4f46e5" : "#dc2626");
            model.put("statusColor", paid ? "#15803d" : "#dc2626");
            model.put("headline", paid ? "Payment Successful & Plan Activated" : "Payment Failed");
            model.put("recipientName", user.getFullName() != null ? user.getFullName() : "Recruiter");
            model.put("companyName", companyName);
            model.put("invoiceNumber", invNo);
            model.put("planLabel", payment.getPlanCode() + " (" + payment.getBillingCycle() + ")");
            model.put("amountLabel", formattedAmount);
            model.put("orderId", payment.getRazorpayOrderId());
            model.put("paymentId", payment.getRazorpayPaymentId());
            model.put("status", payment.getStatus());
            model.put("summaryText", paid
                    ? "Your payment for " + companyName + " is confirmed and your " + payment.getPlanCode() + " plan is now active."
                    : "Your payment attempt for " + companyName + " did not go through"
                    + (failureReason != null && !failureReason.isBlank() ? " (" + failureReason + ")" : "")
                    + ". No real charge was applied.");
            model.put("footerNote", paid
                    ? "You can download your PDF invoice anytime from Recruiter Settings -> Billing."
                    : "You can retry upgrading anytime from Recruiter Settings -> Billing.");

            String subject = paid
                    ? "HireSphere Invoice " + invNo + " — " + payment.getPlanCode() + " Plan Activated"
                    : "HireSphere Payment Failed — Order " + payment.getRazorpayOrderId();

            emailService.send(user.getEmail(), subject, "billing-payment", model);
        } catch (Exception e) {
            log.warn("Could not send billing email for order {}: {}", payment.getRazorpayOrderId(), e.getMessage());
        }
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
