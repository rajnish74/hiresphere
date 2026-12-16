package com.hiresphere.outreach.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "outreach_delivery_logs")
@Getter
@Setter
public class OutreachDeliveryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "enrollment_id", nullable = false)
    private Long enrollmentId;

    @Column(name = "sequence_id", nullable = false)
    private Long sequenceId;

    @Column(name = "step_order", nullable = false)
    private int stepOrder;

    @Column(name = "recipient_email", nullable = false, length = 180)
    private String recipientEmail;

    @Column(nullable = false, length = 250)
    private String subject;

    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "sent_at", nullable = false)
    private Instant sentAt = Instant.now();

    public OutreachDeliveryLog() {
    }
}