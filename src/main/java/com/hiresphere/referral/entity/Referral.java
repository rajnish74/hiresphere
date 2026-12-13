package com.hiresphere.referral.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "referrals")
@Getter
@NoArgsConstructor
public class Referral {

    public enum Status {
        INVITED, CLAIMED, HIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "referrer_user_id", nullable = false, updatable = false)
    private Long referrerUserId;

    @Column(name = "job_id", nullable = false, updatable = false)
    private Long jobId;

    @Column(name = "candidate_name", nullable = false, length = 100)
    private String candidateName;

    @Column(name = "candidate_email", nullable = false, length = 150)
    private String candidateEmail;

    @Column(length = 500)
    private String note;

    @Column(name = "referral_code", nullable = false, unique = true, length = 24)
    private String referralCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.INVITED;

    @Column(name = "claimed_by_user_id")
    private Long claimedByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "claimed_at")
    private Instant claimedAt;

    public Referral(Long referrerUserId, Long jobId, String candidateName,
                    String candidateEmail, String note, String referralCode) {
        this.referrerUserId = referrerUserId;
        this.jobId = jobId;
        this.candidateName = candidateName;
        this.candidateEmail = candidateEmail;
        this.note = note;
        this.referralCode = referralCode;
        this.status = Status.INVITED;
        this.createdAt = Instant.now();
    }

    public void markClaimed(Long userId) {
        this.status = Status.CLAIMED;
        this.claimedByUserId = userId;
        this.claimedAt = Instant.now();
    }

    public void markHired() {
        this.status = Status.HIRED;
    }
}