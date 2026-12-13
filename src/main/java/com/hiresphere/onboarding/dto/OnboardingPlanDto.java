package com.hiresphere.onboarding.dto;

import com.hiresphere.onboarding.entity.OnboardingPlan;
import com.hiresphere.onboarding.entity.OnboardingStatus;
import com.hiresphere.onboarding.entity.OnboardingTask;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record OnboardingPlanDto(
        Long id,
        Long applicationId,
        Long companyId,
        Long candidateUserId,
        String candidateName,
        String jobTitle,
        String companyName,
        OnboardingStatus status,
        LocalDate startDate,
        String welcomeNote,
        int totalTasks,
        int completedTasks,
        int progressPercent,
        Instant createdAt,
        Instant updatedAt,
        List<OnboardingTaskDto> tasks
) {
    public static OnboardingPlanDto from(OnboardingPlan plan, List<OnboardingTask> tasks) {
        int total = tasks.size();
        int done = (int) tasks.stream().filter(OnboardingTask::isCompleted).count();
        int pct = total == 0 ? 0 : (int) Math.round((done * 100.0) / total);
        return new OnboardingPlanDto(
                plan.getId(),
                plan.getApplicationId(),
                plan.getCompanyId(),
                plan.getCandidateUserId(),
                plan.getCandidateName(),
                plan.getJobTitle(),
                plan.getCompanyName(),
                plan.getStatus(),
                plan.getStartDate(),
                plan.getWelcomeNote(),
                total,
                done,
                pct,
                plan.getCreatedAt(),
                plan.getUpdatedAt(),
                tasks.stream().map(OnboardingTaskDto::from).toList()
        );
    }
}