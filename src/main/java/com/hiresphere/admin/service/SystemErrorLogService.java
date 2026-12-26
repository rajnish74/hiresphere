package com.hiresphere.admin.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemErrorLogService {

    public static final int RETENTION_DAYS = 14;
    private static final int MAX_STORED_ROWS = 500;

    private final JdbcTemplate jdbc;

    public record ErrorLogItem(
            Long id,
            String requestId,
            String httpMethod,
            String path,
            String exceptionClass,
            String message,
            Instant createdAt
    ) {}

    public record ErrorMonitorOverview(
            long last24hCount,
            long last7dCount,
            long totalStoredCount,
            int retentionDays,
            List<ErrorLogItem> recentErrors
    ) {}

    public void recordServerError(HttpServletRequest req, Exception ex, String requestId) {
        try {
            String method = req != null && req.getMethod() != null ? truncate(req.getMethod(), 12) : "UNKNOWN";
            String path = req != null && req.getRequestURI() != null ? truncate(req.getRequestURI(), 255) : "/";
            String exClass = ex != null ? truncate(ex.getClass().getSimpleName(), 160) : "Exception";
            String msg = (ex != null && ex.getMessage() != null)
                    ? truncate(ex.getMessage().replaceAll("[\\r\\n]+", " "), 500)
                    : "Unhandled server error";
            String cleanReqId = requestId != null ? truncate(requestId, 64) : null;

            jdbc.update("""
                    INSERT INTO system_error_logs (request_id, http_method, path, exception_class, message)
                    VALUES (?, ?, ?, ?, ?)
                    """, cleanReqId, method, path, exClass, msg);
        } catch (Exception loggingError) {
            log.warn("Could not persist system_error_logs row: {}", loggingError.getMessage());
        }
    }

    public void recordSyntheticTest(String actorEmail) {
        jdbc.update("""
                INSERT INTO system_error_logs (request_id, http_method, path, exception_class, message)
                VALUES (?, 'TEST', '/api/v1/admin/errors/test', 'SyntheticTestEvent', ?)
                """, "test_" + Instant.now().toEpochMilli(), "Triggered by " + actorEmail + " to verify Error Monitor & TTL policy");
    }

    public ErrorMonitorOverview getOverview(int limit) {
        int safeLimit = Math.max(10, Math.min(100, limit));
        Instant now = Instant.now();

        long last24h = queryLong(
                "SELECT COUNT(*) FROM system_error_logs WHERE created_at >= ?",
                Timestamp.from(now.minus(1, ChronoUnit.DAYS)));
        long last7d = queryLong(
                "SELECT COUNT(*) FROM system_error_logs WHERE created_at >= ?",
                Timestamp.from(now.minus(7, ChronoUnit.DAYS)));
        long total = queryLong("SELECT COUNT(*) FROM system_error_logs");

        List<ErrorLogItem> recent = jdbc.query("""
                SELECT id, request_id, http_method, path, exception_class, message, created_at
                FROM system_error_logs
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """, (rs, i) -> {
            Timestamp ts = rs.getTimestamp("created_at");
            return new ErrorLogItem(
                    rs.getLong("id"),
                    rs.getString("request_id"),
                    rs.getString("http_method"),
                    rs.getString("path"),
                    rs.getString("exception_class"),
                    rs.getString("message"),
                    ts != null ? ts.toInstant() : Instant.now()
            );
        }, safeLimit);

        return new ErrorMonitorOverview(last24h, last7d, total, RETENTION_DAYS, recent);
    }

    /** Daily 03:30 AM automatic TTL retention cleanup so DB space never bloats. */
    @Scheduled(cron = "0 30 3 * * *")
    public int purgeExpired() {
        Timestamp cutoff = Timestamp.from(Instant.now().minus(RETENTION_DAYS, ChronoUnit.DAYS));
        int expired = jdbc.update("DELETE FROM system_error_logs WHERE created_at < ?", cutoff);
        int capped = jdbc.update("""
                DELETE FROM system_error_logs
                WHERE id NOT IN (
                    SELECT id FROM system_error_logs ORDER BY created_at DESC, id DESC LIMIT ?
                )
                """, MAX_STORED_ROWS);
        int totalDeleted = expired + capped;
        if (totalDeleted > 0) {
            log.info("SystemErrorLog TTL purge removed {} old row(s)", totalDeleted);
        }
        return totalDeleted;
    }

    public int clearAll() {
        return jdbc.update("DELETE FROM system_error_logs");
    }

    private long queryLong(String sql, Object... args) {
        Long val = jdbc.queryForObject(sql, Long.class, args);
        return val == null ? 0L : val;
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
