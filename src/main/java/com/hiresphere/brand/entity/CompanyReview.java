package com.hiresphere.brand.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "company_reviews")
@Getter
@NoArgsConstructor
public class CompanyReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "author_user_id", nullable = false)
    private Long authorUserId;

    @Column(name = "author_display_name", nullable = false, length = 120)
    private String authorDisplayName;

    @Column(nullable = false)
    private boolean anonymous;

    @Column(name = "role_title", length = 120)
    private String roleTitle;

    @Enumerated(EnumType.STRING)
    @Column(name = "reviewer_badge", nullable = false, length = 24)
    private ReviewerBadge reviewerBadge = ReviewerBadge.COMMUNITY;

    @Column(name = "overall_rating", nullable = false)
    private short overallRating;

    @Column(name = "interview_rating", nullable = false)
    private short interviewRating;

    @Column(name = "culture_rating", nullable = false)
    private short cultureRating;

    @Column(name = "compensation_rating", nullable = false)
    private short compensationRating;

    @Column(name = "recommends_company", nullable = false)
    private boolean recommendsCompany;

    @Column(nullable = false, length = 160)
    private String headline;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String pros;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String cons;

    @Column(name = "recruiter_reply", columnDefinition = "TEXT")
    private String recruiterReply;

    @Column(name = "recruiter_replied_at")
    private Instant recruiterRepliedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public CompanyReview(Long companyId,
                         Long authorUserId,
                         String authorDisplayName,
                         boolean anonymous,
                         String roleTitle,
                         ReviewerBadge reviewerBadge,
                         short overallRating,
                         short interviewRating,
                         short cultureRating,
                         short compensationRating,
                         boolean recommendsCompany,
                         String headline,
                         String pros,
                         String cons) {
        this.companyId = companyId;
        this.authorUserId = authorUserId;
        this.authorDisplayName = authorDisplayName;
        this.anonymous = anonymous;
        this.roleTitle = roleTitle;
        this.reviewerBadge = reviewerBadge;
        this.overallRating = overallRating;
        this.interviewRating = interviewRating;
        this.cultureRating = cultureRating;
        this.compensationRating = compensationRating;
        this.recommendsCompany = recommendsCompany;
        this.headline = headline;
        this.pros = pros;
        this.cons = cons;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void updateContent(String authorDisplayName,
                              boolean anonymous,
                              String roleTitle,
                              ReviewerBadge reviewerBadge,
                              short overallRating,
                              short interviewRating,
                              short cultureRating,
                              short compensationRating,
                              boolean recommendsCompany,
                              String headline,
                              String pros,
                              String cons) {
        this.authorDisplayName = authorDisplayName;
        this.anonymous = anonymous;
        this.roleTitle = roleTitle;
        this.reviewerBadge = reviewerBadge;
        this.overallRating = overallRating;
        this.interviewRating = interviewRating;
        this.cultureRating = cultureRating;
        this.compensationRating = compensationRating;
        this.recommendsCompany = recommendsCompany;
        this.headline = headline;
        this.pros = pros;
        this.cons = cons;
        this.updatedAt = Instant.now();
    }

    public void setOfficialReply(String reply) {
        this.recruiterReply = reply;
        this.recruiterRepliedAt = Instant.now();
        this.updatedAt = Instant.now();
    }
}