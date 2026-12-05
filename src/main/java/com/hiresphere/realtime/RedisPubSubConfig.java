package com.hiresphere.realtime;

import com.hiresphere.notification.stream.NotificationStreamHub;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

@Slf4j
@Configuration
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
public class RedisPubSubConfig {

    @Bean
    public RedisMessageListenerContainer sseRedisListenerContainer(
            RedisConnectionFactory connectionFactory,
            NotificationStreamHub hub) {

        MessageListener listener = (message, pattern) -> {
            String payload = new String(message.getBody(), StandardCharsets.UTF_8);
            try {
                if (payload.startsWith("NUDGE:")) {
                    Long userId = Long.valueOf(payload.substring("NUDGE:".length()));
                    hub.deliverLocalNudge(userId);
                } else if (payload.startsWith("CLOSE:")) {
                    Long userId = Long.valueOf(payload.substring("CLOSE:".length()));
                    hub.deliverLocalCloseAll(userId);
                }
            } catch (Exception e) {
                log.warn("Malformed SSE Redis event '{}': {}", payload, e.getMessage());
            }
        };

        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(listener, new ChannelTopic(RedisSseClusterPublisher.CHANNEL));
        return container;
    }
}