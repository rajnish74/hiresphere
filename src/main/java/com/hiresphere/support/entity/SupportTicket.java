package com.hiresphere.support.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "support_tickets")
@Getter
@Setter
@NoArgsConstructor
public class SupportTicket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_code", nullable = false, unique = true, length = 24)
    private String ticketCode;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_role", nullable = false, length = 20)
    private String userRole;

    @Column(name = "user_email", nullable = false, length = 160)
    private String userEmail;

    @Column(name = "user_name", nullable = false, length = 120)
    private String userName;

    @Column(nullable = false, length = 40)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupportPriority priority = SupportPriority.NORMAL;

    @Column(nullable = false, length = 200)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupportTicketStatus status = SupportTicketStatus.OPEN;

    @Column(name = "admin_reply", columnDefinition = "TEXT")
    private String adminReply;

    @Column(name = "resolved_by_email", length = 160)
    private String resolvedByEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    public void applyAdminReply(SupportTicketStatus nextStatus, String reply, String adminEmail) {
        this.status = nextStatus;
        this.adminReply = reply;
        this.resolvedByEmail = adminEmail;
        this.updatedAt = Instant.now();
        if ((nextStatus == SupportTicketStatus.RESOLVED || nextStatus == SupportTicketStatus.CLOSED)
                && this.resolvedAt == null) {
            this.resolvedAt = Instant.now();
        }
    }
}
