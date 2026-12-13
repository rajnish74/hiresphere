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

    @Column(name = "requires_attachment", nullable = false)
    private boolean requiresAttachment;

    @Column(name = "attachment_storage_key", length = 255)
    private String attachmentStorageKey;

    @Column(name = "attachment_file_name", length = 255)
    private String attachmentFileName;

    @Column(name = "attachment_content_type", length = 100)
    private String attachmentContentType;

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

    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 24)
    private TaskReviewStatus reviewStatus = TaskReviewStatus.PENDING;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    public OnboardingTask(Long planId, String title, String description,
                          TaskCategory category, TaskOwner ownerType,
                          LocalDate dueDate, int sortOrder) {
        this(planId, title, description, category, ownerType, dueDate, sortOrder, false);
    }

    public OnboardingTask(Long planId, String title, String description,
                          TaskCategory category, TaskOwner ownerType,
                          LocalDate dueDate, int sortOrder, boolean requiresAttachment) {
        this.planId = planId;
        this.title = title;
        this.description = description;
        this.category = category != null ? category : TaskCategory.DOCUMENTS;
        this.ownerType = ownerType != null ? ownerType : TaskOwner.CANDIDATE;
        this.dueDate = dueDate;
        this.sortOrder = sortOrder;
        this.requiresAttachment = requiresAttachment;
        this.completed = false;
        this.createdAt = Instant.now();
    }

    public void attachFile(String storageKey, String fileName, String contentType) {
        this.attachmentStorageKey = storageKey;
        this.attachmentFileName = fileName;
        this.attachmentContentType = contentType;
    }
    public void submitAttachment(String storageKey, String fileName, String contentType, Long candidateUserId) {
        this.attachmentStorageKey = storageKey;
        this.attachmentFileName = fileName;
        this.attachmentContentType = contentType;
        this.reviewStatus = TaskReviewStatus.SUBMITTED;
        this.reviewNote = null;
        this.completed = false;
        this.completedAt = null;
        this.completedByUserId = candidateUserId;
        this.completionNote = "Uploaded document: " + fileName;
    }

    public void applyHrReview(boolean approved, Long reviewerUserId, String note) {
        String cleanNote = (note != null && !note.isBlank()) ? note.trim() : null;
        this.reviewNote = cleanNote;
        if (approved) {
            this.reviewStatus = TaskReviewStatus.VERIFIED;
            this.completed = true;
            this.completedAt = Instant.now();
            this.completedByUserId = reviewerUserId;
        } else {
            this.reviewStatus = TaskReviewStatus.CHANGES_REQUESTED;
            this.completed = false;
            this.completedAt = null;
            this.completedByUserId = null;
        }
    }

    public void setCompletion(boolean done, Long actorUserId, String note) {
        this.completed = done;
        if (done) {
            this.reviewStatus = TaskReviewStatus.VERIFIED;
            this.completedAt = Instant.now();
            this.completedByUserId = actorUserId;
            this.completionNote = (note != null && !note.isBlank()) ? note.trim() : null;
        } else {
            this.reviewStatus = this.attachmentStorageKey != null
                    ? TaskReviewStatus.SUBMITTED
                    : TaskReviewStatus.PENDING;
            this.completedAt = null;
            this.completedByUserId = null;
            this.completionNote = null;
        }
    }
}