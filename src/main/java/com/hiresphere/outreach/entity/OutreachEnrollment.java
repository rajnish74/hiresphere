package com.hiresphere.outreach.entity;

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
import java.util.UUID;

@Entity
@Table(name = "outreach_enrollments")
@Getter
@Setter
public class OutreachEnrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sequence_id", nullable = false)
    private Long sequenceId;

    @Column(name = "recruiter_user_id", nullable = false)
    private Long recruiterUserId;

    @Column(name = "candidate_name", nullable = false, length = 120)
    private String candidateName;

    @Column(name = "candidate_email", nullable = false, length = 180)
    private String candidateEmail;

    @Column(name = "current_step_order", nullable = false)
    private int currentStepOrder = 0;

    @Column(nullable = false, length = 20)
    private String status = "ACTIVE";

    @Column(name = "next_send_at")
    private Instant nextSendAt;

    @Column(name = "last_sent_at")
    private Instant lastSentAt;

    @Column(name = "reply_token", length = 64, unique = true)
    private String replyToken;

    @Column(name = "reply_message", columnDefinition = "text")
    private String replyMessage;

    @Column(name = "replied_at")
    private Instant repliedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public OutreachEnrollment() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.replyToken == null || this.replyToken.isBlank()) {
            this.replyToken = UUID.randomUUID().toString().replace("-", "");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
