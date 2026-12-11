package com.hiresphere.webhook;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "webhook_deliveries")
@Getter
@Setter
@NoArgsConstructor
public class WebhookDelivery {

    public enum Status { PENDING, SUCCESS, RETRYING, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long endpointId;

    @Column(nullable = false)
    private Long companyId;

    @Column(nullable = false, length = 50)
    private String eventType;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    private Integer httpStatus;

    @Column(columnDefinition = "TEXT")
    private String responseBody;

    @Column(length = 300)
    private String errorMessage;

    @Column(nullable = false)
    private int attemptCount = 0;

    private Instant nextRetryAt;

    private Instant deliveredAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();
}