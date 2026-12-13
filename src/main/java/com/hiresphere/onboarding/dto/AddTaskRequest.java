package com.hiresphere.onboarding.dto;

import com.hiresphere.onboarding.entity.TaskCategory;
import com.hiresphere.onboarding.entity.TaskOwner;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record AddTaskRequest(
        @NotBlank @Size(max = 200) String title,
        @Size(max = 1000) String description,
        @NotNull TaskCategory category,
        @NotNull TaskOwner ownerType,
        LocalDate dueDate,
        Boolean requiresAttachment
) {
}