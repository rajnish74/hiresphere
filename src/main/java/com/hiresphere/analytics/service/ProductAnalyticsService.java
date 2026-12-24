package com.hiresphere.analytics.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ProductAnalyticsService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Set<String> ALLOWED_EVENTS = Set.of(
            "PAGE_VIEW", "JOB_VIEW", "APPLY_START", "APPLY_SUBMIT", "SIGNUP", "LOGIN", "PLAN_UPGRADE"
    );

    private static final Set<String> ALLOWED_DEVICES = Set.of("DESKTOP", "MOBILE", "TABLET");

    private final JdbcTemplate jdbc;

    public record TrackEventRequest(
            String visitorId,
            String sessionId,
            String eventType,
            String path,
            String deviceType,
            String referrer
    ) {}

    public record DailyPoint(String date, long views, long uniqueVisitors) {}
    public record TopPageRow(String path, long views, long uniqueVisitors) {}
    public record DeviceShare(String deviceType, long visitors, double percentage) {}
    public record FunnelStep(String label, long visitors, double conversionPct) {}

    public record AnalyticsOverview(
            int rangeDays,
            long todayViews,
            long yesterdayViews,
            double viewsDeltaPct,
            long todayUniqueVisitors,
            long yesterdayUniqueVisitors,
            double visitorsDeltaPct,
            long newVisitorsToday,
            long returningVisitorsToday,
            double newVisitorPct,
            double returningVisitorPct,
            long dau,
            long wau,
            long mau,
            double stickinessPct,
            long avgDailyViews,
            List<DailyPoint> dailyTrend,
            List<FunnelStep> funnel,
            List<TopPageRow> topPages,
            List<DeviceShare> devices
    ) {}

    public void recordEvent(TrackEventRequest req, Long userId, String userRole) {
        if (req == null || req.visitorId() == null || req.visitorId().isBlank()) {
            return;
        }
        String visitorId = truncate(req.visitorId().trim(), 64);
        String sessionId = (req.sessionId() == null || req.sessionId().isBlank())
                ? visitorId
                : truncate(req.sessionId().trim(), 64);

        String eventType = req.eventType() == null ? "PAGE_VIEW" : req.eventType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_EVENTS.contains(eventType)) {
            eventType = "PAGE_VIEW";
        }

        String path = sanitizePath(req.path());
        String device = req.deviceType() == null ? "DESKTOP" : req.deviceType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_DEVICES.contains(device)) {
            device = "DESKTOP";
        }

        String referrer = req.referrer() == null || req.referrer().isBlank()
                ? null
                : truncate(req.referrer().trim(), 200);
        String role = (userRole == null || userRole.isBlank())
                ? "ANON"
                : truncate(userRole.replace("ROLE_", "").toUpperCase(Locale.ROOT), 24);

        jdbc.update("""
                INSERT INTO analytics_events
                    (visitor_id, session_id, user_id, user_role, event_type, path, device_type, referrer)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, visitorId, sessionId, userId, role, eventType, path, device, referrer);
    }

    public AnalyticsOverview getOverview(int requestedDays) {
        int days = Math.max(7, Math.min(90, requestedDays));
        LocalDate todayDate = LocalDate.now(IST);
        Instant todayStart = todayDate.atStartOfDay(IST).toInstant();
        Instant yesterdayStart = todayDate.minusDays(1).atStartOfDay(IST).toInstant();
        Instant rangeStart = todayDate.minusDays(days - 1L).atStartOfDay(IST).toInstant();
        Instant now = Instant.now();

        long todayViews = queryLong(
                "SELECT COUNT(*) FROM analytics_events WHERE created_at >= ? AND event_type = 'PAGE_VIEW'",
                Timestamp.from(todayStart));
        long yesterdayViews = queryLong(
                "SELECT COUNT(*) FROM analytics_events WHERE created_at >= ? AND created_at < ? AND event_type = 'PAGE_VIEW'",
                Timestamp.from(yesterdayStart), Timestamp.from(todayStart));

        long todayUnique = queryLong(
                "SELECT COUNT(DISTINCT visitor_id) FROM analytics_events WHERE created_at >= ?",
                Timestamp.from(todayStart));
        long yesterdayUnique = queryLong(
                "SELECT COUNT(DISTINCT visitor_id) FROM analytics_events WHERE created_at >= ? AND created_at < ?",
                Timestamp.from(yesterdayStart), Timestamp.from(todayStart));

        long returningToday = queryLong("""
                SELECT COUNT(DISTINCT t.visitor_id)
                FROM analytics_events t
                WHERE t.created_at >= ?
                  AND EXISTS (
                      SELECT 1 FROM analytics_events prev
                      WHERE prev.visitor_id = t.visitor_id
                        AND prev.created_at < ?
                  )
                """, Timestamp.from(todayStart), Timestamp.from(todayStart));
        long newToday = Math.max(0L, todayUnique - returningToday);

        long dau = queryLong(
                "SELECT COUNT(DISTINCT visitor_id) FROM analytics_events WHERE created_at >= ?",
                Timestamp.from(now.minus(1, ChronoUnit.DAYS)));
        long wau = queryLong(
                "SELECT COUNT(DISTINCT visitor_id) FROM analytics_events WHERE created_at >= ?",
                Timestamp.from(now.minus(7, ChronoUnit.DAYS)));
        long mau = queryLong(
                "SELECT COUNT(DISTINCT visitor_id) FROM analytics_events WHERE created_at >= ?",
                Timestamp.from(now.minus(30, ChronoUnit.DAYS)));

        List<DailyPoint> dailyTrend = buildDailyTrend(todayDate, days, rangeStart);
        long totalRangeViews = dailyTrend.stream().mapToLong(DailyPoint::views).sum();
        long avgDailyViews = Math.round((double) totalRangeViews / days);

        List<FunnelStep> funnel = buildFunnel(now.minus(30, ChronoUnit.DAYS));
        List<TopPageRow> topPages = buildTopPages(rangeStart);
        List<DeviceShare> devices = buildDeviceShares(rangeStart);

        return new AnalyticsOverview(
                days,
                todayViews,
                yesterdayViews,
                deltaPct(todayViews, yesterdayViews),
                todayUnique,
                yesterdayUnique,
                deltaPct(todayUnique, yesterdayUnique),
                newToday,
                returningToday,
                pct(newToday, todayUnique),
                pct(returningToday, todayUnique),
                dau,
                wau,
                mau,
                pct(dau, mau),
                avgDailyViews,
                dailyTrend,
                funnel,
                topPages,
                devices
        );
    }

    private List<DailyPoint> buildDailyTrend(LocalDate todayDate, int days, Instant rangeStart) {
        List<DailyPoint> rows = jdbc.query("""
                SELECT TO_CHAR(created_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD') AS day_key,
                       COUNT(*) AS views,
                       COUNT(DISTINCT visitor_id) AS uniques
                FROM analytics_events
                WHERE created_at >= ? AND event_type = 'PAGE_VIEW'
                GROUP BY day_key
                ORDER BY day_key ASC
                """, (rs, i) -> new DailyPoint(
                rs.getString("day_key"),
                rs.getLong("views"),
                rs.getLong("uniques")
        ), Timestamp.from(rangeStart));

        Map<String, DailyPoint> byDay = new HashMap<>();
        for (DailyPoint row : rows) {
            byDay.put(row.date(), row);
        }

        List<DailyPoint> filled = new ArrayList<>(days);
        for (int i = days - 1; i >= 0; i--) {
            String key = todayDate.minusDays(i).toString();
            filled.add(byDay.getOrDefault(key, new DailyPoint(key, 0L, 0L)));
        }
        return filled;
    }


    private List<FunnelStep> buildFunnel(Instant since) {
        Timestamp ts = Timestamp.from(since);
        long visitedJobs = queryLong("""
                SELECT COUNT(DISTINCT visitor_id)
                FROM analytics_events
                WHERE created_at >= ? AND (path = '/jobs' OR path LIKE '/jobs/%')
                """, ts);
        long viewedDetail = queryLong("""
                SELECT COUNT(DISTINCT visitor_id)
                FROM analytics_events
                WHERE created_at >= ? AND (event_type = 'JOB_VIEW' OR path ~ '^/jobs/[0-9]+')
                """, ts);
        long startedApply = queryLong("""
                SELECT COUNT(DISTINCT visitor_id)
                FROM analytics_events
                WHERE created_at >= ? AND (event_type = 'APPLY_START' OR path ~ '^/jobs/[0-9]+/apply')
                """, ts);
        long applied = queryLong("""
                SELECT COUNT(DISTINCT visitor_id)
                FROM analytics_events
                WHERE created_at >= ? AND event_type = 'APPLY_SUBMIT'
                """, ts);

        long base = Math.max(visitedJobs, viewedDetail);
        return List.of(
                new FunnelStep("Browsed Jobs (/jobs)", visitedJobs, base > 0 ? pct(visitedJobs, base) : 0.0),
                new FunnelStep("Viewed Job Details", viewedDetail, base > 0 ? pct(viewedDetail, base) : 0.0),
                new FunnelStep("Started Apply Form", startedApply, base > 0 ? pct(startedApply, base) : 0.0),
                new FunnelStep("Submitted Application", applied, base > 0 ? pct(applied, base) : 0.0)
        );
    }

    private List<TopPageRow> buildTopPages(Instant rangeStart) {
        return jdbc.query("""
                SELECT path, COUNT(*) AS views, COUNT(DISTINCT visitor_id) AS uniques
                FROM analytics_events
                WHERE created_at >= ? AND event_type = 'PAGE_VIEW'
                GROUP BY path
                ORDER BY views DESC
                LIMIT 8
                """, (rs, i) -> new TopPageRow(
                rs.getString("path"),
                rs.getLong("views"),
                rs.getLong("uniques")
        ), Timestamp.from(rangeStart));
    }

    private List<DeviceShare> buildDeviceShares(Instant rangeStart) {
        record DeviceCount(String deviceType, long uniques) {}

        List<DeviceCount> rows = jdbc.query("""
                SELECT device_type, COUNT(DISTINCT visitor_id) AS uniques
                FROM analytics_events
                WHERE created_at >= ?
                GROUP BY device_type
                ORDER BY uniques DESC
                """, (rs, i) -> new DeviceCount(
                rs.getString("device_type"),
                rs.getLong("uniques")
        ), Timestamp.from(rangeStart));

        long total = rows.stream().mapToLong(DeviceCount::uniques).sum();
        return rows.stream()
                .map(r -> new DeviceShare(r.deviceType(), r.uniques(), pct(r.uniques(), total)))
                .toList();
    }


    private long queryLong(String sql, Object... args) {
        Long val = jdbc.queryForObject(sql, Long.class, args);
        return val == null ? 0L : val;
    }

    private static double pct(long part, long total) {
        if (total <= 0) return 0.0;
        return Math.round(((double) part * 1000.0) / total) / 10.0;
    }

    private static double deltaPct(long current, long previous) {
        if (previous <= 0) return current > 0 ? 100.0 : 0.0;
        return Math.round((((double) (current - previous) * 1000.0) / previous)) / 10.0;
    }

    private static String sanitizePath(String raw) {
        if (raw == null || raw.isBlank()) return "/";
        String clean = raw.trim();
        int qIdx = clean.indexOf('?');
        if (qIdx >= 0) clean = clean.substring(0, qIdx);
        int hIdx = clean.indexOf('#');
        if (hIdx >= 0) clean = clean.substring(0, hIdx);
        if (!clean.startsWith("/")) clean = "/" + clean;
        return truncate(clean, 200);
    }

    private static String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
