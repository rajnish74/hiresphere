package com.hiresphere.messaging.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "application_messages")
@Getter
@Setter
@NoArgsConstructor
public class ApplicationMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Long applicationId;

    @Column(nullable = false, updatable = false)
    private Long senderUserId;

    @Column(nullable = false, updatable = false, length = 20)
    private String senderRole;

    @Column(nullable = false, updatable = false, length = 100)
    private String senderName;

    @Column(nullable = false, columnDefinition = "text")
    private String body;

    private Instant readAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = Instant.now();
        }
    }
}