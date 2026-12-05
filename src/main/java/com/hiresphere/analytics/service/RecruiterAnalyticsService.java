package com.hiresphere.analytics.service;

import com.hiresphere.analytics.dto.RecruiterAnalyticsResponse;
import com.hiresphere.analytics.dto.RecruiterAnalyticsResponse.DailyTrendPoint;
import com.hiresphere.analytics.dto.RecruiterAnalyticsResponse.FunnelStage;
import com.hiresphere.analytics.dto.RecruiterAnalyticsResponse.JobPerformanceRow;
import com.hiresphere.analytics.dto.RecruiterAnalyticsResponse.SummaryMetrics;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.interview.entity.Interview;
import com.hiresphere.interview.entity.InterviewStatus;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.recruiter.dto.CompanySummary;
import com.hiresphere.recruiter.service.CompanyService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecruiterAnalyticsService {

    private static final Set<ApplicationStatus> REACHED_SHORTLIST = Set.of(
            ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.OFFER,
            ApplicationStatus.HIRED
    );

    private static final Set<ApplicationStatus> REACHED_INTERVIEW = Set.of(
            ApplicationStatus.INTERVIEW,
            ApplicationStatus.OFFER,
            ApplicationStatus.HIRED
    );

    private static final Set<ApplicationStatus> REACHED_OFFER = Set.of(
            ApplicationStatus.OFFER,
            ApplicationStatus.HIRED
    );

    private final EntityManager em;
    private final CompanyService companyService;

    @Transactional(readOnly = true)
    public RecruiterAnalyticsResponse getAnalytics(Long recruiterUserId, int requestedDays) {
        int days = Math.max(7, Math.min(requestedDays, 60));
        CompanySummary company = companyService.getOwnCompanySummary(recruiterUserId);

        List<Job> jobs = em.createQuery(
                        "SELECT j FROM Job j WHERE j.companyId = :companyId ORDER BY j.createdAt DESC",
                        Job.class)
                .setParameter("companyId", company.id())
                .getResultList();

        List<JobApplication> apps = em.createQuery(
                        "SELECT a FROM JobApplication a WHERE a.companyId = :companyId",
                        JobApplication.class)
                .setParameter("companyId", company.id())
                .getResultList();

        List<Interview> interviews = em.createQuery(
                        "SELECT i FROM Interview i WHERE i.recruiterUserId = :recruiterId",
                        Interview.class)
                .setParameter("recruiterId", recruiterUserId)
                .getResultList();

        int activeJobs = (int) jobs.stream().filter(j -> j.getStatus() == JobStatus.PUBLISHED).count();
        int totalApps = apps.size();

        int shortlisted = 0;
        int interviewing = 0;
        int offers = 0;
        int hired = 0;
        int rejected = 0;
        int reachedShortlist = 0;
        int reachedInterview = 0;
        int reachedOffer = 0;

        List<Double> hireDurationsDays = new ArrayList<>();

        for (JobApplication a : apps) {
            ApplicationStatus st = a.getStatus();
            if (st == ApplicationStatus.SHORTLISTED) shortlisted++;
            else if (st == ApplicationStatus.INTERVIEW) interviewing++;
            else if (st == ApplicationStatus.OFFER) offers++;
            else if (st == ApplicationStatus.HIRED) {
                hired++;
                if (a.getCreatedAt() != null && a.getUpdatedAt() != null) {
                    double hrs = Duration.between(a.getCreatedAt(), a.getUpdatedAt()).toHours();
                    hireDurationsDays.add(Math.max(0.5, hrs / 24.0));
                }
            } else if (st == ApplicationStatus.REJECTED) rejected++;

            if (REACHED_SHORTLIST.contains(st)) reachedShortlist++;
            if (REACHED_INTERVIEW.contains(st)) reachedInterview++;
            if (REACHED_OFFER.contains(st)) reachedOffer++;
        }

        int confirmedInterviews = (int) interviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.CONFIRMED).count();
        int pendingInterviews = (int) interviews.stream()
                .filter(i -> i.getStatus() == InterviewStatus.PROPOSED).count();

        double shortlistRate = pct(reachedShortlist, totalApps);
        double hireRate = pct(hired, totalApps);
        Double avgDaysToHire = hireDurationsDays.isEmpty()
                ? null
                : round1(hireDurationsDays.stream().mapToDouble(Double::doubleValue).average().orElse(0));

        SummaryMetrics summary = new SummaryMetrics(
                jobs.size(), activeJobs, totalApps,
                shortlisted, interviewing, offers, hired, rejected,
                confirmedInterviews, pendingInterviews,
                shortlistRate, hireRate, avgDaysToHire
        );

        List<FunnelStage> funnel = List.of(
                new FunnelStage("APPLIED", "Total Applicants", totalApps, totalApps > 0 ? 100.0 : 0.0),
                new FunnelStage("SHORTLISTED", "Reached Shortlist", reachedShortlist, pct(reachedShortlist, totalApps)),
                new FunnelStage("INTERVIEW", "Reached Interview", reachedInterview, pct(reachedInterview, totalApps)),
                new FunnelStage("OFFER", "Reached Offer", reachedOffer, pct(reachedOffer, totalApps)),
                new FunnelStage("HIRED", "Hired", hired, pct(hired, totalApps))
        );

        List<DailyTrendPoint> dailyTrend = buildDailyTrend(apps, days);
        List<JobPerformanceRow> jobPerformance = buildJobPerformance(jobs, apps);

        return new RecruiterAnalyticsResponse(
                company.name(), days, summary, funnel, dailyTrend, jobPerformance
        );
    }

    private List<DailyTrendPoint> buildDailyTrend(List<JobApplication> apps, int days) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate start = today.minusDays(days - 1L);

        Map<LocalDate, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < days; i++) {
            counts.put(start.plusDays(i), 0);
        }

        for (JobApplication a : apps) {
            if (a.getCreatedAt() == null) continue;
            LocalDate day = a.getCreatedAt().atZone(ZoneOffset.UTC).toLocalDate();
            if (counts.containsKey(day)) {
                counts.put(day, counts.get(day) + 1);
            }
        }

        return counts.entrySet().stream()
                .map(e -> new DailyTrendPoint(e.getKey().toString(), e.getValue()))
                .toList();
    }

    private List<JobPerformanceRow> buildJobPerformance(List<Job> jobs, List<JobApplication> apps) {
        Map<Long, List<JobApplication>> byJob = apps.stream()
                .collect(Collectors.groupingBy(JobApplication::getJobId));

        return jobs.stream()
                .map(job -> {
                    List<JobApplication> list = byJob.getOrDefault(job.getId(), List.of());
                    int total = list.size();
                    int reachedShort = (int) list.stream()
                            .filter(a -> REACHED_SHORTLIST.contains(a.getStatus())).count();
                    int inInterview = (int) list.stream()
                            .filter(a -> a.getStatus() == ApplicationStatus.INTERVIEW).count();
                    int hiredCount = (int) list.stream()
                            .filter(a -> a.getStatus() == ApplicationStatus.HIRED).count();
                    return new JobPerformanceRow(
                            job.getId(),
                            job.getTitle(),
                            job.getStatus().name(),
                            job.getOpenings(),
                            total,
                            reachedShort,
                            inInterview,
                            hiredCount,
                            pct(reachedShort, total)
                    );
                })
                .sorted(Comparator.comparingInt(JobPerformanceRow::applicants).reversed())
                .toList();
    }

    private static double pct(int num, int den) {
        if (den <= 0) return 0.0;
        return round1((num * 100.0) / den);
    }

    private static double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}