package com.hiresphere.analytics.dto;

import java.util.List;

public record RecruiterAnalyticsResponse(
        String companyName,
        int windowDays,
        SummaryMetrics summary,
        List<FunnelStage> funnel,
        List<DailyTrendPoint> dailyTrend,
        List<JobPerformanceRow> jobPerformance
) {
    public record SummaryMetrics(
            int totalJobs,
            int activeJobs,
            int totalApplications,
            int shortlistedCount,
            int interviewCount,
            int offerCount,
            int hiredCount,
            int rejectedCount,
            int confirmedInterviews,
            int pendingInterviews,
            double shortlistRatePct,
            double hireRatePct,
            Double avgDaysToHire
    ) {
    }

    public record FunnelStage(
            String stage,
            String label,
            int count,
            double conversionPct
    ) {
    }

    public record DailyTrendPoint(
            String date,
            int applications
    ) {
    }

    public record JobPerformanceRow(
            Long jobId,
            String title,
            String status,
            int openings,
            int applicants,
            int shortlisted,
            int interviewing,
            int hired,
            double shortlistRatePct
    ) {
    }
}