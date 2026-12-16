package com.hiresphere.behavioral.repository;

import com.hiresphere.behavioral.entity.BehavioralAssessment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BehavioralAssessmentRepository extends JpaRepository<BehavioralAssessment, Long> {
    Optional<BehavioralAssessment> findByApplicationId(Long applicationId);
    Optional<BehavioralAssessment> findByApplicationIdAndCandidateUserId(Long applicationId, Long candidateUserId);
    Optional<BehavioralAssessment> findByApplicationIdAndCompanyId(Long applicationId, Long companyId);
}