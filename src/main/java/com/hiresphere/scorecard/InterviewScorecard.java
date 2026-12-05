package com.hiresphere.scorecard;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "interview_scorecards")
@Getter
@Setter
@NoArgsConstructor
public class InterviewScorecard {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "application_id", nullable = false)
    private Long applicationId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "reviewer_user_id", nullable = false)
    private Long reviewerUserId;

    @Column(name = "reviewer_name", nullable = false, length = 120)
    private String reviewerName;

    @Column(name = "round_name", nullable = false, length = 80)
    private String roundName;

    @Column(name = "technical_rating", nullable = false)
    private short technicalRating;

    @Column(name = "problem_solving_rating", nullable = false)
    private short problemSolvingRating;

    @Column(name = "communication_rating", nullable = false)
    private short communicationRating;

    @Column(name = "culture_fit_rating", nullable = false)
    private short cultureFitRating;

    @Column(name = "overall_score", nullable = false)
    private double overallScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommendation", nullable = false, length = 20)
    private HireRecommendation recommendation;

    @Column(name = "strengths", columnDefinition = "TEXT")
    private String strengths;

    @Column(name = "concerns", columnDefinition = "TEXT")
    private String concerns;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}