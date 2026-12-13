package com.hiresphere.onboarding.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "onboarding_tasks")
@Getter
@NoArgsConstructor
public class OnboardingTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", nullable = false)
    private Long planId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TaskCategory category = TaskCategory.DOCUMENTS;

    @Enumerated(EnumType.STRING)
    @Column(name = "owner_type", nullable = false, length = 20)
    private TaskOwner ownerType = TaskOwner.CANDIDATE;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean completed;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "completed_by_user_id")
    private Long completedByUserId;

    @Column(name = "completion_note", length = 500)
    private String completionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public OnboardingTask(Long planId,
                          String title,
                          String description,
                          TaskCategory category,
                          TaskOwner ownerType,
                          LocalDate dueDate,
                          int sortOrder) {
        this.planId = planId;
        this.title = title;
        this.description = description;
        this.category = category != null ? category : TaskCategory.DOCUMENTS;
        this.ownerType = ownerType != null ? ownerType : TaskOwner.CANDIDATE;
        this.dueDate = dueDate;
        this.sortOrder = sortOrder;
        this.completed = false;
        this.createdAt = Instant.now();
    }

    public void setCompletion(boolean done, Long actorUserId, String note) {
        this.completed = done;
        if (done) {
            this.completedAt = Instant.now();
            this.completedByUserId = actorUserId;
            this.completionNote = (note != null && !note.isBlank()) ? note.trim() : null;
        } else {
            this.completedAt = null;
            this.completedByUserId = null;
            this.completionNote = null;
        }
    }
}