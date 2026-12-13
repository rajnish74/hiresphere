package com.hiresphere.onboarding.repository;

import com.hiresphere.onboarding.entity.OnboardingTask;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OnboardingTaskRepository extends JpaRepository<OnboardingTask, Long> {

    List<OnboardingTask> findByPlanIdOrderBySortOrderAscIdAsc(Long planId);

    List<OnboardingTask> findByPlanIdInOrderBySortOrderAscIdAsc(Collection<Long> planIds);

    Optional<OnboardingTask> findByIdAndPlanId(Long id, Long planId);
}