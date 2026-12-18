package com.hiresphere.application.dto;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record RecruiterApplicationResponse(
        Long id,
        Long jobId,
        String jobTitle,
        Long candidateUserId,
        String candidateName,
        String applicantEmail,
        String candidateHeadline,
        ApplicationStatus status,
        List<ApplicationStatus> allowedNextStatuses,
        String coverLetter,
        String resumeName,
        Instant appliedAt,
        List<TimelineEntry> timeline,
        String phone,
        String currentLocation,
        BigDecimal expectedSalary,
        LocalDate availableFrom) {

    public static RecruiterApplicationResponse from(JobApplication a) {
        return from(a, null);
    }

    public static RecruiterApplicationResponse from(JobApplication a, String applicantEmail) {
        return new RecruiterApplicationResponse(
                a.getId(),
                a.getJobId(),
                a.getJobTitle(),
                a.getCandidateUserId(),
                a.getCandidateName(),
                applicantEmail,
                a.getCandidateHeadline(),
                a.getStatus(),
                a.getStatus().nextForRecruiter().stream().sorted().toList(),
                a.getCoverLetter(),
                a.getResumeOriginalName(),
                a.getCreatedAt(),
                a.getHistory().stream().map(TimelineEntry::from).toList(),
                a.getPhone(),
                a.getCurrentLocation(),
                a.getExpectedSalary(),
                a.getAvailableFrom());
    }
}