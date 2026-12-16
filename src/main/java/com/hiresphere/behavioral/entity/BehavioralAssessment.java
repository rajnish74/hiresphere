package com.hiresphere.behavioral.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "behavioral_assessments")
@Getter
@Setter
@NoArgsConstructor
public class BehavioralAssessment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false, unique = true)
    private Long applicationId;

    @Column(name = "job_id", nullable = false)
    private Long jobId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Column(name = "recruiter_user_id", nullable = false)
    private Long recruiterUserId;

    @Column(nullable = false, length = 20)
    private String status = "ASSIGNED";

    @Column(name = "answers_json", columnDefinition = "TEXT")
    private String answersJson;

    @Column(name = "ownership_score")
    private Integer ownershipScore;

    @Column(name = "collaboration_score")
    private Integer collaborationScore;

    @Column(name = "adaptability_score")
    private Integer adaptabilityScore;

    @Column(name = "communication_score")
    private Integer communicationScore;

    @Column(name = "execution_score")
    private Integer executionScore;

    @Column(name = "overall_fit_score")
    private Integer overallFitScore;

    @Column(length = 80)
    private String archetype;

    @Column(length = 500)
    private String summary;

    @Column(name = "probe_questions", columnDefinition = "TEXT")
    private String probeQuestions;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @PrePersist
    void onCreate() {
        if (this.assignedAt == null) {
            this.assignedAt = Instant.now();
        }
    }
}