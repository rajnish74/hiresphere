package com.hiresphere.screening.repository;

import com.hiresphere.screening.entity.ScreeningAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ScreeningAssignmentRepository extends JpaRepository<ScreeningAssignment, Long> {

    Optional<ScreeningAssignment> findByApplicationId(Long applicationId);

    Optional<ScreeningAssignment> findByIdAndCandidateUserId(Long id, Long candidateUserId);
}