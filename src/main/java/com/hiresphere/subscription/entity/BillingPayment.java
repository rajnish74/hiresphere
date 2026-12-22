package com.hiresphere.subscription.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "billing_payments")
@Getter
@Setter
@NoArgsConstructor
public class BillingPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "actor_user_id", nullable = false)
    private Long actorUserId;

    @Column(name = "idempotency_key", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "plan_code", nullable = false, length = 32)
    private String planCode;

    @Column(name = "billing_cycle", nullable = false, length = 16)
    private String billingCycle;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "currency", nullable = false, length = 8)
    private String currency = "INR";

    @Column(name = "razorpay_order_id", nullable = false, unique = true, length = 80)
    private String razorpayOrderId;

    @Column(name = "razorpay_payment_id", unique = true, length = 80)
    private String razorpayPaymentId;

    @Column(name = "status", nullable = false, length = 20)
    private String status = "CREATED";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "paid_at")
    private Instant paidAt;
}
