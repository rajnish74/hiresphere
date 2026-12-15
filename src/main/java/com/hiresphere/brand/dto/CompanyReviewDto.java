package com.hiresphere.brand.dto;

import com.hiresphere.brand.entity.CompanyReview;
import com.hiresphere.brand.entity.ReviewerBadge;

import java.time.Instant;

public record CompanyReviewDto(
        Long id,
        Long companyId,
        String authorName,
        boolean anonymous,
        boolean mine,
        String roleTitle,
        ReviewerBadge reviewerBadge,
        int overallRating,
        int interviewRating,
        int cultureRating,
        int compensationRating,
        boolean recommendsCompany,
        String headline,
        String pros,
        String cons,
        String recruiterReply,
        Instant recruiterRepliedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static CompanyReviewDto from(CompanyReview r, Long viewerUserId) {
        boolean isMine = viewerUserId != null && viewerUserId.equals(r.getAuthorUserId());
        return new CompanyReviewDto(
                r.getId(),
                r.getCompanyId(),
                r.isAnonymous() ? "Anonymous Candidate" : r.getAuthorDisplayName(),
                r.isAnonymous(),
                isMine,
                r.getRoleTitle(),
                r.getReviewerBadge(),
                r.getOverallRating(),
                r.getInterviewRating(),
                r.getCultureRating(),
                r.getCompensationRating(),
                r.isRecommendsCompany(),
                r.getHeadline(),
                r.getPros(),
                r.getCons(),
                r.getRecruiterReply(),
                r.getRecruiterRepliedAt(),
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}