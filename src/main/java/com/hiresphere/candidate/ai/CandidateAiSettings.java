package com.hiresphere.candidate.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "candidate_ai_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CandidateAiSettings {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private boolean allowAiReview;

    @Column(nullable = false)
    private Instant updatedAt;

    public CandidateAiSettings(Long userId, boolean allowAiReview, Instant updatedAt) {
        this.userId = userId;
        this.allowAiReview = allowAiReview;
        this.updatedAt = updatedAt;
    }
}