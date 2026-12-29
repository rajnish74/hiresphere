package com.hiresphere.apikey.controller;

import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;

import com.hiresphere.apikey.service.ApiKeyService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;

@Tag(name = "External Employer API (X-API-Key)", description = "Programmatic company-scoped endpoints authenticated via X-API-Key")
@RestController
@RequestMapping("/api/v1/external/v1")
@RequiredArgsConstructor
public class ExternalPublicApiController {

    private final ApiKeyService apiKeyService;
    private final JdbcTemplate jdbc;

    public record WhoAmIResponse(
            Long companyId,
            String companyName,
            String keyName,
            Set<String> scopes,
            long requestCount
    ) {}

    public record ExternalJobItem(
            Long id,
            String title,
            String location,
            String jobType,
            String workMode,
            String status,
            Instant publishedAt
    ) {}

    public record ExternalApplicationItem(
            Long id,
            Long jobId,
            String jobTitle,
            String candidateName,
            String status,
            Instant appliedAt
    ) {}

    @Operation(summary = "Verify API key validity and view company scope")
    @RateLimit(RateLimitPolicy.PUBLIC)
    @GetMapping("/whoami")
    public ApiResponse<WhoAmIResponse> whoAmI(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {
        var auth = apiKeyService.authenticate(apiKey, null);
        return ApiResponse.ok(new WhoAmIResponse(
                auth.companyId(), auth.companyName(), auth.keyName(), auth.scopes(), auth.requestCount()
        ));
    }

    @Operation(summary = "List published jobs for the API key's company (requires JOBS_READ)")
    @RateLimit(RateLimitPolicy.PUBLIC)
    @GetMapping("/jobs")
    public ApiResponse<List<ExternalJobItem>> listJobs(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {
        var auth = apiKeyService.authenticate(apiKey, "JOBS_READ");
        List<ExternalJobItem> jobs = jdbc.query("""
                SELECT id, title, location, job_type, work_mode, status, published_at
                FROM jobs
                WHERE company_id = ? AND deleted = false AND status = 'PUBLISHED'
                ORDER BY published_at DESC NULLS LAST, id DESC
                LIMIT 100
                """, (rs, i) -> {
            Timestamp pub = rs.getTimestamp("published_at");
            return new ExternalJobItem(
                    rs.getLong("id"),
                    rs.getString("title"),
                    rs.getString("location"),
                    rs.getString("job_type"),
                    rs.getString("work_mode"),
                    rs.getString("status"),
                    pub != null ? pub.toInstant() : null
            );
        }, auth.companyId());
        return ApiResponse.ok(jobs);
    }

    @Operation(summary = "List recent applications for the API key's company (requires APPLICATIONS_READ)")
    @RateLimit(RateLimitPolicy.PUBLIC)
    @GetMapping("/applications")
    public ApiResponse<List<ExternalApplicationItem>> listApplications(
            @RequestHeader(value = "X-API-Key", required = false) String apiKey) {
        var auth = apiKeyService.authenticate(apiKey, "APPLICATIONS_READ");
        List<ExternalApplicationItem> apps = jdbc.query("""
                SELECT a.id, a.job_id, j.title AS job_title, u.full_name AS candidate_name,
                       a.status, a.created_at
                FROM applications a
                JOIN jobs j ON j.id = a.job_id
                JOIN users u ON u.id = a.candidate_user_id
                WHERE j.company_id = ? AND a.deleted = false
                ORDER BY a.created_at DESC
                LIMIT 100
                """, (rs, i) -> {
            Timestamp created = rs.getTimestamp("created_at");
            return new ExternalApplicationItem(
                    rs.getLong("id"),
                    rs.getLong("job_id"),
                    rs.getString("job_title"),
                    rs.getString("candidate_name"),
                    rs.getString("status"),
                    created != null ? created.toInstant() : null
            );
        }, auth.companyId());
        return ApiResponse.ok(apps);
    }
}
