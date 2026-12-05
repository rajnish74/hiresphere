package com.hiresphere.realtime;

import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Admin System Health", description = "Redis Pub/Sub cluster status and latency telemetry")
@RestController
@RequestMapping("/api/v1/admin/system")
@PreAuthorize("hasRole('ADMIN')")
public class AdminRedisStatusController {

    public record RedisStatusResponse(boolean enabled, boolean connected, long pingMs, String sseMode) {
    }

    private final boolean enabled;
    private final ObjectProvider<StringRedisTemplate> redisProvider;

    public AdminRedisStatusController(
            @Value("${app.redis.enabled:false}") boolean enabled,
            ObjectProvider<StringRedisTemplate> redisProvider) {
        this.enabled = enabled;
        this.redisProvider = redisProvider;
    }

    @Operation(summary = "Check Redis Pub/Sub connection and ping latency")
    @GetMapping("/redis-status")
    public ApiResponse<RedisStatusResponse> status() {
        if (!enabled) {
            return ApiResponse.ok(new RedisStatusResponse(false, false, -1, "LOCAL_IN_MEMORY"));
        }
        StringRedisTemplate tpl = redisProvider.getIfAvailable();
        if (tpl == null || tpl.getConnectionFactory() == null) {
            return ApiResponse.ok(new RedisStatusResponse(true, false, -1, "LOCAL_FALLBACK"));
        }
        long start = System.nanoTime();
        try (var conn = tpl.getConnectionFactory().getConnection()) {
            String pong = conn.ping();
            long ms = Math.max(1, (System.nanoTime() - start) / 1_000_000);
            boolean ok = "PONG".equalsIgnoreCase(pong);
            return ApiResponse.ok(new RedisStatusResponse(true, ok, ms, ok ? "REDIS_PUBSUB" : "LOCAL_FALLBACK"));
        } catch (Exception e) {
            return ApiResponse.ok(new RedisStatusResponse(true, false, -1, "LOCAL_FALLBACK"));
        }
    }
}