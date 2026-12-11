package com.hiresphere.ai.coach;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "career_coach_messages")
@Getter
@NoArgsConstructor
public class CareerCoachMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(nullable = false, length = 16, updatable = false)
    private String role; // "USER" or "ASSISTANT"

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public CareerCoachMessage(Long userId, String role, String content) {
        this.userId = userId;
        this.role = role;
        this.content = content;
        this.createdAt = Instant.now();
    }
}