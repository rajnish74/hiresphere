package com.hiresphere.scorecard;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewScorecardRepository extends JpaRepository<InterviewScorecard, Long> {
    List<InterviewScorecard> findAllByApplicationIdOrderByCreatedAtDesc(Long applicationId);
    Optional<InterviewScorecard> findByIdAndCompanyId(Long id, Long companyId);
}