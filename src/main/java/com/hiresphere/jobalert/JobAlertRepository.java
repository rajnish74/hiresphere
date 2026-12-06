package com.hiresphere.jobalert;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JobAlertRepository extends JpaRepository<JobAlert, Long> {
    List<JobAlert> findAllByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);
    Optional<JobAlert> findByIdAndCandidateUserId(Long id, Long candidateUserId);
    long countByCandidateUserId(Long candidateUserId);
    List<JobAlert> findAllByActiveTrue();
}