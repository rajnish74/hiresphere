package com.hiresphere.realtime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisSseClusterPublisher implements SseClusterPublisher {

    public static final String CHANNEL = "hiresphere:sse:events";

    private final StringRedisTemplate redisTemplate;

    @Override
    public void publishNudge(Long userId) {
        publish("NUDGE:" + userId);
    }

    @Override
    public void publishCloseAll(Long userId) {
        publish("CLOSE:" + userId);
    }

    private void publish(String payload) {
        try {
            redisTemplate.convertAndSend(CHANNEL, payload);
        } catch (Exception e) {
            log.warn("Redis Pub/Sub publish failed for {}: {}", payload, e.getMessage());
        }
    }
}