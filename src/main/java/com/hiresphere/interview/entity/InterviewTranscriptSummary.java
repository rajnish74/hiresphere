package com.hiresphere.interview.entity;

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
@Table(name = "interview_transcript_summaries")
@Getter
@Setter
public class InterviewTranscriptSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "interview_id", nullable = false, unique = true)
    private Long interviewId;

    @Column(name = "recruiter_user_id", nullable = false)
    private Long recruiterUserId;

    @Column(name = "raw_transcript", nullable = false, columnDefinition = "text")
    private String rawTranscript;

    @Column(name = "executive_summary", nullable = false, columnDefinition = "text")
    private String executiveSummary;

    @Column(name = "recommendation", nullable = false, length = 32)
    private String recommendation;

    @Column(name = "overall_score", nullable = false)
    private int overallScore;

    @Column(name = "technical_score", nullable = false)
    private int technicalScore;

    @Column(name = "communication_score", nullable = false)
    private int communicationScore;

    @Column(name = "problem_solving_score", nullable = false)
    private int problemSolvingScore;

    @Column(name = "strengths_json", nullable = false, columnDefinition = "text")
    private String strengthsJson = "[]";

    @Column(name = "concerns_json", nullable = false, columnDefinition = "text")
    private String concernsJson = "[]";

    @Column(name = "topics_json", nullable = false, columnDefinition = "text")
    private String topicsJson = "[]";

    @Column(name = "follow_up_questions_json", nullable = false, columnDefinition = "text")
    private String followUpQuestionsJson = "[]";

    @Column(name = "source", nullable = false, length = 20)
    private String source = "AI";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public InterviewTranscriptSummary() {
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