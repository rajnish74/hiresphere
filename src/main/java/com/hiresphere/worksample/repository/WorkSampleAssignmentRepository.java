package com.hiresphere.worksample.repository;

import com.hiresphere.worksample.entity.WorkSampleAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WorkSampleAssignmentRepository extends JpaRepository<WorkSampleAssignment, Long> {
    Optional<WorkSampleAssignment> findByApplicationId(Long applicationId);
    Optional<WorkSampleAssignment> findByApplicationIdAndCandidateUserId(Long applicationId, Long candidateUserId);
    Optional<WorkSampleAssignment> findByApplicationIdAndCompanyId(Long applicationId, Long companyId);
}