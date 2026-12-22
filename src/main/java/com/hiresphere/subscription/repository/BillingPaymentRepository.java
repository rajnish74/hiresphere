package com.hiresphere.subscription.repository;

import com.hiresphere.subscription.entity.BillingPayment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BillingPaymentRepository extends JpaRepository<BillingPayment, Long> {

    Optional<BillingPayment> findByCompanyIdAndIdempotencyKey(Long companyId, String idempotencyKey);

    Optional<BillingPayment> findByRazorpayOrderId(String razorpayOrderId);

    Optional<BillingPayment> findByIdAndCompanyId(Long id, Long companyId);

    List<BillingPayment> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<BillingPayment> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<BillingPayment> findByStatusOrderByCreatedAtDesc(String status, Pageable pageable);

    long countByStatus(String status);

    @Query("select coalesce(sum(p.amountPaise), 0) from BillingPayment p where p.status = 'PAID'")
    long sumPaidAmountPaise();
}
