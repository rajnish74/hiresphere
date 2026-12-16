package com.hiresphere.worksample.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "work_sample_assignments")
@Getter
@Setter
@NoArgsConstructor
public class WorkSampleAssignment {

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

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String brief;

    @Column(name = "tech_stack", length = 240)
    private String techStack;

    @Column(name = "starter_repo_url", length = 500)
    private String starterRepoUrl;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(nullable = false, length = 20)
    private String status = "ASSIGNED";

    @Column(name = "repo_url", length = 500)
    private String repoUrl;

    @Column(name = "live_demo_url", length = 500)
    private String liveDemoUrl;

    @Column(name = "submission_notes", columnDefinition = "TEXT")
    private String submissionNotes;

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "code_quality_score")
    private Integer codeQualityScore;

    @Column(name = "architecture_score")
    private Integer architectureScore;

    @Column(name = "correctness_score")
    private Integer correctnessScore;

    @Column(name = "documentation_score")
    private Integer documentationScore;

    @Column(name = "overall_score_pct")
    private Integer overallScorePct;

    @Column(name = "reviewer_feedback", columnDefinition = "TEXT")
    private String reviewerFeedback;

    @Column(name = "evaluated_at")
    private Instant evaluatedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}