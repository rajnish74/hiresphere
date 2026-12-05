package com.hiresphere.assessment.repository;

import com.hiresphere.assessment.entity.SkillAssessment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SkillAssessmentRepository extends JpaRepository<SkillAssessment, Long> {

    @EntityGraph(attributePaths = "questions")
    List<SkillAssessment> findTop20ByCandidateUserIdOrderByStartedAtDesc(Long candidateUserId);

    @EntityGraph(attributePaths = "questions")
    Optional<SkillAssessment> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    List<SkillAssessment> findByCandidateUserIdAndPassedTrueOrderByScorePctDesc(Long candidateUserId);
}