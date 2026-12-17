package com.hiresphere.subscription.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "company_subscriptions")
@Getter
@Setter
@NoArgsConstructor
public class CompanySubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false, unique = true)
    private Long companyId;

    @Column(name = "plan_code", nullable = false, length = 24)
    private String planCode = "FREE";

    @Column(nullable = false, length = 24)
    private String status = "ACTIVE";

    @Column(name = "billing_cycle", nullable = false, length = 16)
    private String billingCycle = "MONTHLY";

    @Column(name = "price_inr", nullable = false)
    private int priceInr = 0;

    @Column(name = "max_active_jobs", nullable = false)
    private int maxActiveJobs = 3;

    @Column(name = "max_team_seats", nullable = false)
    private int maxTeamSeats = 2;

    @Column(name = "max_monthly_ai_credits", nullable = false)
    private int maxMonthlyAiCredits = 100;

    @Column(name = "test_mode", nullable = false)
    private boolean testMode = true;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "renews_at")
    private Instant renewsAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}