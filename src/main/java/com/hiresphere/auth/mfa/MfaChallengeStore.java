package com.hiresphere.auth.mfa;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MfaChallengeStore {

    private static final Duration TTL = Duration.ofMinutes(5);
    private static final String PREFIX = "hiresphere:mfa:challenge:";

    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, LocalEntry> fallback = new ConcurrentHashMap<>();

    private record LocalEntry(Long userId, Instant expiresAt) {}

    public MfaChallengeStore(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redis = redisProvider.getIfAvailable();
    }

    public String create(Long userId) {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        if (redis != null) {
            try {
                redis.opsForValue().set(PREFIX + token, userId.toString(), TTL);
                return token;
            } catch (Exception ignored) {
            }
        }
        fallback.put(token, new LocalEntry(userId, Instant.now().plus(TTL)));
        return token;
    }

    public Optional<Long> getUserId(String token) {
        if (token == null || token.isBlank()) return Optional.empty();

        if (redis != null) {
            try {
                String raw = redis.opsForValue().get(PREFIX + token);
                if (raw != null) return Optional.of(Long.valueOf(raw));
            } catch (Exception ignored) {
            }
        }

        LocalEntry entry = fallback.get(token);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            fallback.remove(token);
            return Optional.empty();
        }
        return Optional.of(entry.userId());
    }

    public void delete(String token) {
        if (token == null || token.isBlank()) return;
        if (redis != null) {
            try {
                redis.delete(PREFIX + token);
            } catch (Exception ignored) {
            }
        }
        fallback.remove(token);
    }
}