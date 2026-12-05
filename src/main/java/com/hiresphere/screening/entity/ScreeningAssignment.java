package com.hiresphere.screening.entity;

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
@Table(name = "screening_assignments")
@Getter
@Setter
@NoArgsConstructor
public class ScreeningAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long testId;

    @Column(nullable = false, unique = true)
    private Long applicationId;

    @Column(nullable = false)
    private Long candidateUserId;

    @Column(nullable = false)
    private Long recruiterUserId;

    @Column(nullable = false, length = 20)
    private String status = "ASSIGNED";

    private Integer scorePct;
    private Integer correctCount;
    private Integer totalQuestions;

    @Column(nullable = false)
    private boolean passed = false;

    @Column(nullable = false)
    private int tabSwitchCount = 0;

    @Column(nullable = false, updatable = false)
    private Instant assignedAt;

    private Instant completedAt;

    @PrePersist
    void onCreate() {
        if (this.assignedAt == null) this.assignedAt = Instant.now();
    }
}