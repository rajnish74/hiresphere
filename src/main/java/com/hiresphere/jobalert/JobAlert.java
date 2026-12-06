package com.hiresphere.jobalert;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "job_alerts")
@Getter
@Setter
@NoArgsConstructor
public class JobAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "alert_name", nullable = false, length = 100)
    private String alertName;

    @Column(name = "keywords", length = 200)
    private String keywords;

    @Column(name = "location", length = 100)
    private String location;

    @Column(name = "work_mode", length = 20)
    private String workMode;

    @Column(name = "min_salary_annual", precision = 12, scale = 2)
    private BigDecimal minSalaryAnnual;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled = true;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "last_matched_at")
    private Instant lastMatchedAt;

    @Column(name = "match_count", nullable = false)
    private int matchCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}