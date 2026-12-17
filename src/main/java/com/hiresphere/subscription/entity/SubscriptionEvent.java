package com.hiresphere.subscription.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "subscription_events")
@Getter
@Setter
@NoArgsConstructor
public class SubscriptionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "from_plan", length = 24)
    private String fromPlan;

    @Column(name = "to_plan", nullable = false, length = 24)
    private String toPlan;

    @Column(name = "billing_cycle", nullable = false, length = 16)
    private String billingCycle;

    @Column(name = "amount_inr", nullable = false)
    private int amountInr;

    @Column(length = 240)
    private String note;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}