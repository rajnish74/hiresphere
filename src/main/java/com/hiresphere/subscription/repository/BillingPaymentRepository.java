package com.hiresphere.subscription.repository;

import com.hiresphere.subscription.entity.BillingPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BillingPaymentRepository extends JpaRepository<BillingPayment, Long> {
    Optional<BillingPayment> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);
    Optional<BillingPayment> findByRazorpayOrderId(String razorpayOrderId);
}
