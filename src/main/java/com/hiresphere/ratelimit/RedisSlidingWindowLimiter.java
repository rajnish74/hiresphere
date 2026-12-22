package com.hiresphere.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
public class RedisSlidingWindowLimiter {

    public record Decision(boolean allowed, long limit, long remainingTokens, long retryAfterSeconds) {
    }

    private static final String SLIDING_WINDOW_LUA = """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local windowMs = tonumber(ARGV[2])
            local limit = tonumber(ARGV[3])
            local member = ARGV[4]

            redis.call('ZREMRANGEBYSCORE', key, 0, now - windowMs)
            local count = redis.call('ZCARD', key)
            if count < limit then
                redis.call('ZADD', key, now, member)
                redis.call('PEXPIRE', key, windowMs)
                return {1, limit - count - 1, 0}
            else
                local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                local retryMs = windowMs
                if oldest[2] then
                    retryMs = math.max(1000, windowMs - (now - tonumber(oldest[2])))
                end
                return {0, 0, math.ceil(retryMs / 1000)}
            end
            """;

    private final ObjectProvider<StringRedisTemplate> redisProvider;
    private final DefaultRedisScript<List> script;
    private final LocalSlidingWindowLimiter localLimiter = new LocalSlidingWindowLimiter();

    public RedisSlidingWindowLimiter(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redisProvider = redisProvider;
        this.script = new DefaultRedisScript<>(SLIDING_WINDOW_LUA, List.class);
    }

    public Decision check(String key, RateLimitPolicy policy) {
        StringRedisTemplate redis = redisProvider.getIfAvailable();
        if (redis == null) {
            return checkLocally(key, policy);
        }
        long nowMs = System.currentTimeMillis();
        long windowMs = policy.getWindowSeconds() * 1000L;
        String uniqueMember = nowMs + "-" + UUID.randomUUID();

        try {
            @SuppressWarnings("unchecked")
            List<Long> res = redis.execute(
                    script,
                    List.of(key),
                    String.valueOf(nowMs),
                    String.valueOf(windowMs),
                    String.valueOf(policy.getMaxRequests()),
                    uniqueMember
            );
            if (res == null || res.size() < 3) {
                return checkLocally(key, policy);            }
            boolean allowed = res.get(0) == 1L;
            long remaining = Math.max(0L, res.get(1));
            long retryAfter = Math.max(0L, res.get(2));
            return new Decision(allowed, policy.getMaxRequests(), remaining, retryAfter);
        } catch (Exception e) {
            log.warn("Redis rate limiter unavailable, using in-memory fallback for key {}: {}", key, e.getMessage());
            return checkLocally(key, policy);
        }
    }


    private Decision checkLocally(String key, RateLimitPolicy policy) {
        LocalSlidingWindowLimiter.Result r = localLimiter.check(
                key, policy.getMaxRequests(), policy.getWindowSeconds() * 1000L, System.currentTimeMillis());
        return new Decision(r.allowed(), policy.getMaxRequests(), r.remaining(), r.retryAfterSeconds());
    }
}