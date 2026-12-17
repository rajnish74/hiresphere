package com.hiresphere.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
public class HireSphereMetrics {

    private final MeterRegistry registry;
    private final JdbcTemplate jdbcTemplate;

    private final AtomicInteger publishedJobs = new AtomicInteger(0);
    private final AtomicInteger totalApplications = new AtomicInteger(0);
    private final AtomicInteger totalUsers = new AtomicInteger(0);
    private final AtomicInteger verifiedCompanies = new AtomicInteger(0);

    private Counter recommendationCacheHits;
    private Counter recommendationCacheMisses;

    @PostConstruct
    void init() {
        Gauge.builder("hiresphere_jobs_published", publishedJobs, AtomicInteger::get)
                .description("Currently published active jobs")
                .register(registry);
        Gauge.builder("hiresphere_applications_total", totalApplications, AtomicInteger::get)
                .description("Total job applications submitted")
                .register(registry);
        Gauge.builder("hiresphere_users_total", totalUsers, AtomicInteger::get)
                .description("Total registered users")
                .register(registry);
        Gauge.builder("hiresphere_companies_verified", verifiedCompanies, AtomicInteger::get)
                .description("Verified employer companies")
                .register(registry);

        this.recommendationCacheHits = Counter.builder("hiresphere_recommendation_cache_total")
                .tag("result", "hit")
                .description("Recommendation engine Redis cache hits")
                .register(registry);
        this.recommendationCacheMisses = Counter.builder("hiresphere_recommendation_cache_total")
                .tag("result", "miss")
                .description("Recommendation engine Redis cache misses")
                .register(registry);

        refreshBusinessGauges();
    }

    @Scheduled(fixedDelay = 30000)
    public void refreshBusinessGauges() {
        publishedJobs.set(safeCount("SELECT COUNT(*) FROM jobs WHERE status = 'PUBLISHED' AND deleted = FALSE"));
        totalApplications.set(safeCount("SELECT COUNT(*) FROM applications"));
        totalUsers.set(safeCount("SELECT COUNT(*) FROM users"));
        verifiedCompanies.set(safeCount("SELECT COUNT(*) FROM companies WHERE verification_status = 'VERIFIED' AND deleted = FALSE"));
    }

    public void recordRecommendationCache(boolean hit) {
        if (hit) {
            recommendationCacheHits.increment();
        } else {
            recommendationCacheMisses.increment();
        }
    }

    private int safeCount(String sql) {
        try {
            Integer val = jdbcTemplate.queryForObject(sql, Integer.class);
            return val == null ? 0 : val;
        } catch (Exception ignored) {
            return 0;
        }
    }
}