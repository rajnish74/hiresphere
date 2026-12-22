package com.hiresphere.subscription;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.subscription.entity.BillingPayment;
import com.hiresphere.subscription.entity.SubscriptionPlan;
import com.hiresphere.subscription.repository.BillingPaymentRepository;
import com.hiresphere.subscription.repository.BillingWebhookEventRepository;
import com.hiresphere.subscription.service.RazorpayBillingService;
import com.hiresphere.subscription.service.RazorpaySignatureVerifier;
import com.hiresphere.subscription.service.SubscriptionService;
import com.hiresphere.tenant.TenantGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RazorpayBillingTest {

    @Mock private BillingPaymentRepository paymentRepo;
    @Mock private BillingWebhookEventRepository webhookEventRepo;
    @Mock private SubscriptionService subscriptionService;
    @Mock private CompanyService companyService;
    @Mock private TenantGuard tenantGuard;

    private RazorpaySignatureVerifier verifier;
    private RazorpayBillingService service;

    @BeforeEach
    void setUp() {
        verifier = new RazorpaySignatureVerifier();
        service = new RazorpayBillingService(
                paymentRepo,
                webhookEventRepo,
                subscriptionService,
                companyService,
                null,
                null,
                null,
                new com.hiresphere.subscription.service.InvoicePdfGenerator(),
                tenantGuard,
                verifier,
                JsonMapper.builder().build()
        );

        ReflectionTestUtils.setField(service, "webhookSecret", "whsec_test_123");
    }

    @Test
    void checkoutSignatureVerificationShouldRejectTamperedPayload() {
        String sig = verifier.hmacSha256Hex("order_1|pay_1", "secret_abc");
        assertThat(verifier.verifyCheckoutSignature("order_1", "pay_1", sig, "secret_abc")).isTrue();
        assertThat(verifier.verifyCheckoutSignature("order_1", "pay_2", sig, "secret_abc")).isFalse();
        assertThat(verifier.verifyCheckoutSignature("order_1", "pay_1", sig, "wrong")).isFalse();
    }

    @Test
    void webhookShouldRejectInvalidSignature() {
        assertThatThrownBy(() -> service.handleWebhook("{\"event\":\"payment.captured\"}", "bad_sig", "evt_1"))
                .isInstanceOf(AppException.class);
        verifyNoInteractions(subscriptionService);
    }

    @Test
    void webhookShouldBeIdempotentOnDuplicateEventId() {
        String body = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_99\",\"order_id\":\"order_99\"}}}}";
        String sig = verifier.hmacSha256Hex(body, "whsec_test_123");

        BillingPayment payment = new BillingPayment();
        payment.setCompanyId(10L);
        payment.setActorUserId(5L);
        payment.setPlanCode("PRO");
        payment.setBillingCycle("MONTHLY");
        payment.setRazorpayOrderId("order_99");
        payment.setStatus("CREATED");

        when(webhookEventRepo.existsByEventId("evt_dup")).thenReturn(false).thenReturn(true);
        when(paymentRepo.findByRazorpayOrderId("order_99")).thenReturn(Optional.of(payment));

        assertThat(service.handleWebhook(body, sig, "evt_dup")).isEqualTo("processed");
        assertThat(service.handleWebhook(body, sig, "evt_dup")).isEqualTo("already_processed");

        verify(subscriptionService, times(1)).activatePaidPlan(10L, 5L, SubscriptionPlan.PRO, "MONTHLY", "pay_99");
    }
}
