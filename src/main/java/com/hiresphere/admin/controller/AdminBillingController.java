package com.hiresphere.admin.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.dto.PageResponse;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.subscription.entity.BillingPayment;
import com.hiresphere.subscription.entity.CompanySubscription;
import com.hiresphere.subscription.repository.BillingPaymentRepository;
import com.hiresphere.subscription.repository.CompanySubscriptionRepository;
import com.hiresphere.subscription.service.RazorpayBillingService;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Tag(name = "Admin Billing & Revenue", description = "Platform-wide SaaS revenue, company plans, payment ledger & invoices")
@RestController
@RequestMapping("/api/v1/admin/billing")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminBillingController {

    private final BillingPaymentRepository paymentRepo;
    private final CompanySubscriptionRepository subscriptionRepo;
    private final CompanyRepository companyRepo;
    private final UserRepository userRepo;
    private final RazorpayBillingService billingService;

    public record AdminBillingSummary(
            long totalRevenueInr,
            long paidPaymentsCount,
            long pendingPaymentsCount,
            long failedPaymentsCount,
            long totalCompanies,
            long freePlanCount,
            long proPlanCount,
            long enterprisePlanCount,
            long estimatedMrrInr
    ) {}

    public record AdminCompanySubscriptionRow(
            Long companyId,
            String companyName,
            String ownerEmail,
            String planCode,
            String status,
            String billingCycle,
            int priceInr,
            Instant renewsAt,
            Instant updatedAt
    ) {}

    @Operation(summary = "Platform-wide billing & revenue KPI summary")
    @GetMapping("/summary")
    public ApiResponse<AdminBillingSummary> getSummary() {
        long totalRevenueInr = paymentRepo.sumPaidAmountPaise() / 100L;
        long paidCount = paymentRepo.countByStatus("PAID");
        long pendingCount = paymentRepo.countByStatus("CREATED");
        long failedCount = paymentRepo.countByStatus("FAILED");

        List<Company> companies = companyRepo.findAll();
        Map<Long, CompanySubscription> subByCompany = subscriptionRepo.findAll().stream()
                .collect(Collectors.toMap(CompanySubscription::getCompanyId, Function.identity(), (a, b) -> b));

        long free = 0;
        long pro = 0;
        long enterprise = 0;
        long mrr = 0;

        for (Company c : companies) {
            CompanySubscription sub = subByCompany.get(c.getId());
            String code = sub == null ? "FREE" : sub.getPlanCode();
            if ("PRO".equals(code)) {
                pro++;
                mrr += sub.getPriceInr();
            } else if ("ENTERPRISE".equals(code)) {
                enterprise++;
                mrr += sub.getPriceInr();
            } else {
                free++;
            }
        }

        return ApiResponse.ok(new AdminBillingSummary(
                totalRevenueInr, paidCount, pendingCount, failedCount,
                companies.size(), free, pro, enterprise, mrr
        ));
    }

    @Operation(summary = "List all companies with their current subscription plan & billing amount")
    @GetMapping("/subscriptions")
    public ApiResponse<List<AdminCompanySubscriptionRow>> listSubscriptions() {
        List<Company> companies = companyRepo.findAll();
        Map<Long, CompanySubscription> subByCompany = subscriptionRepo.findAll().stream()
                .collect(Collectors.toMap(CompanySubscription::getCompanyId, Function.identity(), (a, b) -> b));
        Map<Long, String> emailByOwner = userRepo.findAllById(
                        companies.stream().map(Company::getOwnerId).distinct().toList()
                ).stream()
                .collect(Collectors.toMap(User::getId, User::getEmail, (a, b) -> a));

        List<AdminCompanySubscriptionRow> rows = companies.stream()
                .map(c -> {
                    CompanySubscription s = subByCompany.get(c.getId());
                    return new AdminCompanySubscriptionRow(
                            c.getId(),
                            c.getName(),
                            emailByOwner.getOrDefault(c.getOwnerId(), "-"),
                            s != null ? s.getPlanCode() : "FREE",
                            s != null ? s.getStatus() : "ACTIVE",
                            s != null ? s.getBillingCycle() : "MONTHLY",
                            s != null ? s.getPriceInr() : 0,
                            s != null ? s.getRenewsAt() : null,
                            s != null ? s.getUpdatedAt() : c.getUpdatedAt()
                    );
                })
                .sorted(Comparator.comparingInt(AdminCompanySubscriptionRow::priceInr).reversed()
                        .thenComparing(AdminCompanySubscriptionRow::companyName))
                .toList();

        return ApiResponse.ok(rows);
    }

    @Operation(summary = "Paginated platform-wide payment ledger (filterable by PAID, CREATED, FAILED)")
    @GetMapping("/payments")
    public ApiResponse<PageResponse<RazorpayBillingService.PaymentLedgerItem>> listPayments(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<BillingPayment> result = (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status))
                ? paymentRepo.findAllByOrderByCreatedAtDesc(pageable)
                : paymentRepo.findByStatusOrderByCreatedAtDesc(status.trim().toUpperCase(Locale.ROOT), pageable);

        Map<Long, String> companyNames = companyRepo.findAllById(
                        result.getContent().stream().map(BillingPayment::getCompanyId).distinct().toList()
                ).stream()
                .collect(Collectors.toMap(Company::getId, Company::getName, (a, b) -> a));

        return ApiResponse.ok(PageResponse.of(result, p ->
                billingService.toLedgerItem(p, companyNames.getOrDefault(p.getCompanyId(), "Company #" + p.getCompanyId()))));
    }

    @Operation(summary = "Download PDF invoice for any payment record")
    @GetMapping("/invoices/{paymentId}/pdf")
    public ResponseEntity<byte[]> downloadInvoice(@PathVariable Long paymentId) {
        var pdf = billingService.generateAdminInvoicePdf(paymentId);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(pdf.filename()).build().toString())
                .body(pdf.bytes());
    }
}
