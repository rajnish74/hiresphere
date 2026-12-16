package com.hiresphere.reference.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "reference_checks")
@Getter
@Setter
public class ReferenceCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "recruiter_user_id", nullable = false)
    private Long recruiterUserId;

    @Column(name = "candidate_name", nullable = false, length = 120)
    private String candidateName;

    @Column(name = "job_title", nullable = false, length = 150)
    private String jobTitle;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(name = "referee_name", nullable = false, length = 120)
    private String refereeName;

    @Column(name = "referee_email", nullable = false, length = 180)
    private String refereeEmail;

    @Column(nullable = false, length = 80)
    private String relationship;

    @Column(nullable = false, unique = true, length = 64)
    private String token;

    @Column(nullable = false, length = 20)
    private String status = "PENDING";

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "technical_rating")
    private Integer technicalRating;

    @Column(name = "teamwork_rating")
    private Integer teamworkRating;

    @Column(name = "ownership_rating")
    private Integer ownershipRating;

    @Column(name = "communication_rating")
    private Integer communicationRating;

    @Column(name = "overall_rating")
    private Double overallRating;

    @Column(name = "would_rehire")
    private Boolean wouldRehire;

    @Column(columnDefinition = "text")
    private String strengths;

    @Column(name = "growth_areas", columnDefinition = "text")
    private String growthAreas;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public ReferenceCheck() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}