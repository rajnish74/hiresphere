package com.hiresphere.screening.repository;

import com.hiresphere.screening.entity.JobScreeningTest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JobScreeningTestRepository extends JpaRepository<JobScreeningTest, Long> {

    @EntityGraph(attributePaths = "questions")
    Optional<JobScreeningTest> findByJobId(Long jobId);

    @EntityGraph(attributePaths = "questions")
    Optional<JobScreeningTest> findWithQuestionsById(Long id);
}