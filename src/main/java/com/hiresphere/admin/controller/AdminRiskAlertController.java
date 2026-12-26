package com.hiresphere.admin.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobReportStatus;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.recruiter.entity.CompanyStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Tag(name = "Admin Trust & Risk", description = "Automated fraud, spam, and platform risk anomaly alerts")
@RestController
@RequestMapping("/api/v1/admin/risk-alerts")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminRiskAlertController {

    private static final BigDecimal SALARY_OUTLIER_THRESHOLD = new BigDecimal("20000000");

    public record RiskAlert(
            String severity,
            String category,
            String title,
            String detail,
            String actionPath
    ) {
    }

    public record RiskReportResponse(
            String status,
            Instant scannedAt,
            List<RiskAlert> alerts
    ) {
    }

    private final EntityManager em;

    @Operation(summary = "Run automated trust, spam, and anomaly checks across platform data")
    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<RiskReportResponse> scan() {
        List<RiskAlert> alerts = new ArrayList<>();

        Instant last24h = Instant.now().minus(24, ChronoUnit.HOURS);
        List<Object[]> bursts = em.createQuery("""
                        SELECT j.companyId, COUNT(j)
                          FROM Job j
                         WHERE j.createdAt >= :since
                         GROUP BY j.companyId
                        HAVING COUNT(j) >= 5
                        """, Object[].class)
                .setParameter("since", last24h)
                .getResultList();

        for (Object[] row : bursts) {
            Long companyId = (Long) row[0];
            Long count = (Long) row[1];
            alerts.add(new RiskAlert(
                    "HIGH",
                    "JOB_SPAM_BURST",
                    "Rapid job posting burst detected",
                    "Company #" + companyId + " posted " + count + " openings in the last 24 hours.",
                    "/admin/jobs"
            ));
        }

        List<Job> outliers = em.createQuery("""
                        SELECT j FROM Job j
                         WHERE j.status = :pub
                           AND (j.salaryMax > :cap OR (j.salaryMin IS NOT NULL AND j.salaryMax IS NOT NULL AND j.salaryMin > j.salaryMax))
                        """, Job.class)
                .setParameter("pub", JobStatus.PUBLISHED)
                .setParameter("cap", SALARY_OUTLIER_THRESHOLD)
                .setMaxResults(5)
                .getResultList();

        for (Job job : outliers) {
            alerts.add(new RiskAlert(
                    "MEDIUM",
                    "SALARY_OUTLIER",
                    "Unusual salary range on \"" + job.getTitle() + "\"",
                    "Review compensation bounds to prevent misleading or spam listings.",
                    "/admin/jobs"
            ));
        }

        List<Object[]> heavyReports = em.createQuery("""
                        SELECT r.jobTitle, COUNT(r)
                          FROM JobReport r
                         WHERE r.status = :open
                         GROUP BY r.jobId, r.jobTitle
                        HAVING COUNT(r) >= 2
                        """, Object[].class)
                .setParameter("open", JobReportStatus.OPEN)
                .getResultList();

        for (Object[] row : heavyReports) {
            String title = (String) row[0];
            Long count = (Long) row[1];
            alerts.add(new RiskAlert(
                    "HIGH",
                    "HIGH_REPORT_VOLUME",
                    "Multiple user reports on \"" + title + "\"",
                    count + " open candidate reports require moderator review.",
                    "/admin/reports"
            ));
        }

        Long pendingCompanies = em.createQuery(
                        "SELECT COUNT(c) FROM Company c WHERE c.verificationStatus = :pending", Long.class)
                .setParameter("pending", CompanyStatus.PENDING)
                .getSingleResult();

        if (pendingCompanies != null && pendingCompanies > 0) {
            alerts.add(new RiskAlert(
                    pendingCompanies >= 5 ? "MEDIUM" : "LOW",
                    "VERIFICATION_BACKLOG",
                    pendingCompanies + " company verification" + (pendingCompanies > 1 ? "s" : "") + " awaiting review",
                    "Approve or reject pending employers to keep recruiter onboarding fast.",
                    "/admin/companies"
            ));
        }

        String status = alerts.isEmpty() ? "HEALTHY" : "ATTENTION_NEEDED";
        return ApiResponse.ok(new RiskReportResponse(status, Instant.now(), alerts));
    }
}