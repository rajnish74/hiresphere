package com.hiresphere.onboarding.dto;

import com.hiresphere.onboarding.entity.OnboardingTask;
import com.hiresphere.onboarding.entity.TaskCategory;
import com.hiresphere.onboarding.entity.TaskOwner;
import com.hiresphere.onboarding.entity.TaskReviewStatus;

import java.time.Instant;
import java.time.LocalDate;

public record OnboardingTaskDto(
        Long id,
        Long planId,
        String title,
        String description,
        TaskCategory category,
        TaskOwner ownerType,
        LocalDate dueDate,
        int sortOrder,
        boolean requiresAttachment,
        boolean hasAttachment,
        String attachmentFileName,
        TaskReviewStatus reviewStatus,
        String reviewNote,
        boolean completed,
        boolean overdue,
        Instant completedAt,
        String completionNote
) {
    public static OnboardingTaskDto from(OnboardingTask t) {
        boolean isOverdue = !t.isCompleted()
                && t.getDueDate() != null
                && t.getDueDate().isBefore(LocalDate.now());
        return new OnboardingTaskDto(
                t.getId(),
                t.getPlanId(),
                t.getTitle(),
                t.getDescription(),
                t.getCategory(),
                t.getOwnerType(),
                t.getDueDate(),
                t.getSortOrder(),
                t.isRequiresAttachment(),
                t.getAttachmentStorageKey() != null,
                t.getAttachmentFileName(),
                t.getReviewStatus(),
                t.getReviewNote(),
                t.isCompleted(),
                isOverdue,
                t.getCompletedAt(),
                t.getCompletionNote()
        );
    }
}