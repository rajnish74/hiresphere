package com.hiresphere.onboarding.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "onboarding_plans")
@Getter
@NoArgsConstructor
public class OnboardingPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false, unique = true)
    private Long applicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "candidate_name", nullable = false, length = 160)
    private String candidateName;

    @Column(name = "job_title", nullable = false, length = 200)
    private String jobTitle;

    @Column(name = "company_name", nullable = false, length = 200)
    private String companyName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private OnboardingStatus status = OnboardingStatus.IN_PROGRESS;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "welcome_note", columnDefinition = "TEXT")
    private String welcomeNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OnboardingPlan(Long applicationId,
                          Long companyId,
                          Long candidateUserId,
                          String candidateName,
                          String jobTitle,
                          String companyName,
                          LocalDate startDate,
                          String welcomeNote) {
        this.applicationId = applicationId;
        this.companyId = companyId;
        this.candidateUserId = candidateUserId;
        this.candidateName = candidateName;
        this.jobTitle = jobTitle;
        this.companyName = companyName;
        this.startDate = startDate;
        this.welcomeNote = welcomeNote;
        this.status = OnboardingStatus.IN_PROGRESS;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateDetails(LocalDate startDate, String welcomeNote) {
        this.startDate = startDate;
        this.welcomeNote = welcomeNote;
        this.updatedAt = Instant.now();
    }

    public void syncStatus(boolean allTasksCompleted) {
        this.status = allTasksCompleted ? OnboardingStatus.COMPLETED : OnboardingStatus.IN_PROGRESS;
        this.updatedAt = Instant.now();
    }
}