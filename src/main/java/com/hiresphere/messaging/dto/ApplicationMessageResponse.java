package com.hiresphere.messaging.dto;

import com.hiresphere.messaging.entity.ApplicationMessage;

import java.time.Instant;

public record ApplicationMessageResponse(
        Long id,
        Long senderUserId,
        String senderRole,
        String senderName,
        String body,
        Instant readAt,
        Instant createdAt,
        boolean mine
) {
    public static ApplicationMessageResponse from(ApplicationMessage m, Long viewerUserId) {
        return new ApplicationMessageResponse(
                m.getId(),
                m.getSenderUserId(),
                m.getSenderRole(),
                m.getSenderName(),
                m.getBody(),
                m.getReadAt(),
                m.getCreatedAt(),
                m.getSenderUserId().equals(viewerUserId)
        );
    }
}