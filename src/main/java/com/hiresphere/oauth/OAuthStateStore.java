package com.hiresphere.oauth;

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
public class OAuthStateStore {

    private static final Duration STATE_TTL = Duration.ofMinutes(5);
    private static final String KEY_PREFIX = "hiresphere:oauth:state:";

    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, LocalEntry> localFallback = new ConcurrentHashMap<>();

    public record StatePayload(String provider, String role) {}
    private record LocalEntry(StatePayload payload, Instant expiresAt) {}

    public OAuthStateStore(ObjectProvider<StringRedisTemplate> redisProvider) {
        this.redis = redisProvider.getIfAvailable();
    }

    public String create(String provider, String role) {
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        String value = provider + "|" + role;

        if (redis != null) {
            try {
                redis.opsForValue().set(KEY_PREFIX + state, value, STATE_TTL);
                return state;
            } catch (Exception ignored) {
            }
        }
        localFallback.put(state, new LocalEntry(new StatePayload(provider, role), Instant.now().plus(STATE_TTL)));
        return state;
    }

    public Optional<StatePayload> consume(String state) {
        if (state == null || state.isBlank()) return Optional.empty();

        if (redis != null) {
            try {
                String raw = redis.opsForValue().getAndDelete(KEY_PREFIX + state);
                if (raw != null) {
                    String[] parts = raw.split("\\|", 2);
                    if (parts.length == 2) return Optional.of(new StatePayload(parts[0], parts[1]));
                }
            } catch (Exception ignored) {
            }
        }

        LocalEntry entry = localFallback.remove(state);
        if (entry == null || Instant.now().isAfter(entry.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(entry.payload());
    }
}