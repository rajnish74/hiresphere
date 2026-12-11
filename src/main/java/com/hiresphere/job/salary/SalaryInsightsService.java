package com.hiresphere.job.salary;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SalaryInsightsService {

    // Mirrors V18__salary_period.sql annualization formula using midpoint of min/max
    private static final String ANNUAL_MID_EXPR = """
            ((COALESCE(j.salary_min, j.salary_max) + COALESCE(j.salary_max, j.salary_min)) / 2.0)
            * CASE j.salary_period WHEN 'MONTH' THEN 12 WHEN 'HOUR' THEN 2000 ELSE 1 END
            """;

    private final JdbcTemplate jdbc;

    public record Summary(
            long sampleSize,
            long minAnnual,
            long p25Annual,
            long medianAnnual,
            long p75Annual,
            long maxAnnual,
            String currency
    ) {}

    public record Bucket(String label, long jobCount, long medianAnnual) {}

    public record SalaryInsightsResponse(
            Summary summary,
            List<Bucket> byLocation,
            List<Bucket> byWorkMode,
            List<Bucket> byExperience,
            List<Bucket> topPayingSkills
    ) {}

    @Transactional(readOnly = true)
    public SalaryInsightsResponse getInsights(
            String q,
            String location,
            String workMode,
            Integer minExp,
            Integer maxExp
    ) {
        StringBuilder where = new StringBuilder("""
                WHERE j.deleted = false
                  AND j.hidden = false
                  AND j.status = 'PUBLISHED'
                  AND (j.salary_min IS NOT NULL OR j.salary_max IS NOT NULL)
                """);
        List<Object> params = new ArrayList<>();

        if (q != null && !q.isBlank()) {
            where.append(" AND LOWER(j.title) LIKE ?");
            params.add("%" + q.trim().toLowerCase() + "%");
        }
        if (location != null && !location.isBlank()) {
            where.append(" AND LOWER(COALESCE(j.location, '')) LIKE ?");
            params.add("%" + location.trim().toLowerCase() + "%");
        }
        if (workMode != null && !workMode.isBlank()) {
            where.append(" AND j.work_mode = ?");
            params.add(workMode.trim().toUpperCase());
        }
        if (minExp != null) {
            where.append(" AND j.min_experience_years >= ?");
            params.add(minExp);
        }
        if (maxExp != null) {
            where.append(" AND j.min_experience_years <= ?");
            params.add(maxExp);
        }

        Object[] args = params.toArray();

        Summary summary = querySummary(where.toString(), args);
        if (summary.sampleSize() == 0) {
            return new SalaryInsightsResponse(summary, List.of(), List.of(), List.of(), List.of());
        }

        return new SalaryInsightsResponse(
                summary,
                queryByLocation(where.toString(), args),
                queryByWorkMode(where.toString(), args),
                queryByExperience(where.toString(), args),
                queryTopSkills(where.toString(), args)
        );
    }

    private Summary querySummary(String where, Object[] args) {
        String sql = """
                SELECT COUNT(*),
                       COALESCE(ROUND(MIN(%s)), 0),
                       COALESCE(ROUND(PERCENTILE_CONT(0.25) WITHIN GROUP (ORDER BY %s)), 0),
                       COALESCE(ROUND(PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY %s)), 0),
                       COALESCE(ROUND(PERCENTILE_CONT(0.75) WITHIN GROUP (ORDER BY %s)), 0),
                       COALESCE(ROUND(MAX(%s)), 0)
                FROM jobs j
                %s
                """.formatted(
                ANNUAL_MID_EXPR, ANNUAL_MID_EXPR, ANNUAL_MID_EXPR,
                ANNUAL_MID_EXPR, ANNUAL_MID_EXPR, where
        );

        return jdbc.queryForObject(sql, (rs, rowNum) -> new Summary(
                rs.getLong(1),
                rs.getLong(2),
                rs.getLong(3),
                rs.getLong(4),
                rs.getLong(5),
                rs.getLong(6),
                "INR"
        ), args);
    }

    private List<Bucket> queryByLocation(String where, Object[] args) {
        String sql = """
                SELECT COALESCE(NULLIF(TRIM(j.location), ''), 'Unspecified') AS grp,
                       COUNT(*) AS cnt,
                       COALESCE(ROUND(PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY %s)), 0) AS med
                FROM jobs j
                %s
                GROUP BY grp
                ORDER BY med DESC, cnt DESC
                LIMIT 8
                """.formatted(ANNUAL_MID_EXPR, where);
        return jdbc.query(sql, (rs, i) -> new Bucket(rs.getString(1), rs.getLong(2), rs.getLong(3)), args);
    }

    private List<Bucket> queryByWorkMode(String where, Object[] args) {
        String sql = """
                SELECT j.work_mode AS grp,
                       COUNT(*) AS cnt,
                       COALESCE(ROUND(PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY %s)), 0) AS med
                FROM jobs j
                %s
                GROUP BY j.work_mode
                ORDER BY med DESC
                """.formatted(ANNUAL_MID_EXPR, where);
        return jdbc.query(sql, (rs, i) -> new Bucket(rs.getString(1), rs.getLong(2), rs.getLong(3)), args);
    }

    private List<Bucket> queryByExperience(String where, Object[] args) {
        String sql = """
                SELECT CASE
                           WHEN j.min_experience_years <= 1 THEN '0–1 yrs (Entry)'
                           WHEN j.min_experience_years <= 4 THEN '2–4 yrs (Mid)'
                           ELSE '5+ yrs (Senior)'
                       END AS grp,
                       COUNT(*) AS cnt,
                       COALESCE(ROUND(PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY %s)), 0) AS med
                FROM jobs j
                %s
                GROUP BY grp
                ORDER BY MIN(j.min_experience_years)
                """.formatted(ANNUAL_MID_EXPR, where);
        return jdbc.query(sql, (rs, i) -> new Bucket(rs.getString(1), rs.getLong(2), rs.getLong(3)), args);
    }

    private List<Bucket> queryTopSkills(String where, Object[] args) {
        String sql = """
                SELECT s.name AS grp,
                       COUNT(DISTINCT j.id) AS cnt,
                       COALESCE(ROUND(PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY %s)), 0) AS med
                FROM jobs j
                JOIN job_skills js ON js.job_id = j.id
                JOIN skills s ON s.id = js.skill_id
                %s
                GROUP BY s.name
                ORDER BY med DESC, cnt DESC
                LIMIT 10
                """.formatted(ANNUAL_MID_EXPR, where);
        return jdbc.query(sql, (rs, i) -> new Bucket(rs.getString(1), rs.getLong(2), rs.getLong(3)), args);
    }
}