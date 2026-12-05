package com.hiresphere.application.dto;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;

import java.time.Instant;

public record AdminApplicationSummary(
        Long id,
        Long jobId,
        String jobTitle,
        Long companyId,
        String companyName,
        Long candidateUserId,
        String candidateName,
        String candidateHeadline,
        ApplicationStatus status,
        Instant appliedAt,
        Instant updatedAt) {

    public static AdminApplicationSummary from(JobApplication a) {
        return new AdminApplicationSummary(
                a.getId(),
                a.getJobId(),
                a.getJobTitle(),
                a.getCompanyId(),
                a.getCompanyName(),
                a.getCandidateUserId(),
                a.getCandidateName(),
                a.getCandidateHeadline(),
                a.getStatus(),
                a.getCreatedAt(),
                a.getUpdatedAt());
    }
}