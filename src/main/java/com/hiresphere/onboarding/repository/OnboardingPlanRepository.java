package com.hiresphere.onboarding.repository;

import com.hiresphere.onboarding.entity.OnboardingPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OnboardingPlanRepository extends JpaRepository<OnboardingPlan, Long> {

    Optional<OnboardingPlan> findByApplicationId(Long applicationId);

    Optional<OnboardingPlan> findByIdAndCompanyId(Long id, Long companyId);

    Optional<OnboardingPlan> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    List<OnboardingPlan> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<OnboardingPlan> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);
}