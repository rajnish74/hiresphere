package com.hiresphere.admin.service;

import com.hiresphere.admin.dto.PlatformStats;
import com.hiresphere.admin.dto.PlatformTrends;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.service.JobApplicationService;
import com.hiresphere.job.service.JobModerationService;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.user.entity.Role;
import com.hiresphere.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final UserService userService;
    private final CompanyService companyService;
    private final JobModerationService jobModerationService;
    private final JobApplicationService applicationService;

    @Transactional(readOnly = true)
    public PlatformStats get() {
        Instant now = Instant.now();
        Instant weekAgo = now.minus(7, ChronoUnit.DAYS);

        Map<ApplicationStatus, Long> applicationsByStatus = applicationService.platformStatusCounts();
        long applicationTotal = applicationsByStatus.values().stream().mapToLong(Long::longValue).sum();

        return new PlatformStats(
                userService.stats(weekAgo),
                companyService.countByStatus(),
                new PlatformStats.JobStats(jobModerationService.countByStatus(), jobModerationService.countHidden()),
                new PlatformStats.ApplicationStats(applicationTotal, applicationsByStatus,
                        applicationService.countSince(weekAgo)),
                now);
    }

    @Transactional(readOnly = true)
    public PlatformTrends trends(int days) {
        int clamped = Math.min(Math.max(days, 7), 30);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate start = today.minusDays(clamped - 1L);
        Instant since = start.atStartOfDay(ZoneOffset.UTC).toInstant();

        Map<LocalDate, Map<Role, Long>> signups = userService.dailySignupsSince(since);
        Map<LocalDate, Long> apps = applicationService.dailyApplicationsSince(since);

        List<PlatformTrends.DailyPoint> points = new ArrayList<>(clamped);
        for (int i = 0; i < clamped; i++) {
            LocalDate day = start.plusDays(i);
            Map<Role, Long> dayRoles = signups.getOrDefault(day, Map.of());
            points.add(new PlatformTrends.DailyPoint(
                    day,
                    dayRoles.getOrDefault(Role.CANDIDATE, 0L),
                    dayRoles.getOrDefault(Role.RECRUITER, 0L),
                    apps.getOrDefault(day, 0L)));
        }
        return new PlatformTrends(clamped, points);
    }
}