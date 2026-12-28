package com.hiresphere.support.dto;

import com.hiresphere.support.entity.SupportTicket;

import java.time.Instant;

public record SupportTicketDto(
        Long id,
        String ticketCode,
        Long userId,
        String userRole,
        String userEmail,
        String userName,
        String category,
        String priority,
        String subject,
        String description,
        String status,
        String adminReply,
        String resolvedByEmail,
        Instant createdAt,
        Instant updatedAt,
        Instant resolvedAt
) {
    public static SupportTicketDto from(SupportTicket t) {
        return new SupportTicketDto(
                t.getId(), t.getTicketCode(), t.getUserId(), t.getUserRole(),
                t.getUserEmail(), t.getUserName(), t.getCategory(),
                t.getPriority().name(), t.getSubject(), t.getDescription(),
                t.getStatus().name(), t.getAdminReply(), t.getResolvedByEmail(),
                t.getCreatedAt(), t.getUpdatedAt(), t.getResolvedAt()
        );
    }
}
