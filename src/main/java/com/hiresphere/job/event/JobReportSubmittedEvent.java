package com.hiresphere.job.event;

public record JobReportSubmittedEvent(Long reporterUserId, Long jobId, String jobTitle) {
}
