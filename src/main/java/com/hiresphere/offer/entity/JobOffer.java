package com.hiresphere.offer.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "job_offers")
@Getter
@Setter
@NoArgsConstructor
public class JobOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false, unique = true)
    private Long applicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "job_title", nullable = false, length = 150)
    private String jobTitle;

    @Column(name = "company_name", nullable = false, length = 150)
    private String companyName;

    @Column(name = "candidate_name", nullable = false, length = 120)
    private String candidateName;

    @Column(name = "offered_ctc", nullable = false, length = 80)
    private String offeredCtc;

    @Column(name = "joining_date", nullable = false)
    private LocalDate joiningDate;

    @Column(name = "work_location", nullable = false, length = 120)
    private String workLocation;

    @Column(name = "employment_type", nullable = false, length = 40)
    private String employmentType;

    @Column(name = "expires_at", nullable = false)
    private LocalDate expiresAt;

    @Column(name = "terms_notes", columnDefinition = "TEXT")
    private String termsNotes;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OfferStatus status = OfferStatus.SENT;

    @Column(name = "signed_name", length = 120)
    private String signedName;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "decline_reason", length = 500)
    private String declineReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}