package com.hiresphere.mockinterview.repository;

import com.hiresphere.mockinterview.entity.MockInterviewSession;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MockInterviewRepository extends JpaRepository<MockInterviewSession, Long> {

    @EntityGraph(attributePaths = "turns")
    List<MockInterviewSession> findTop15ByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    @EntityGraph(attributePaths = "turns")
    Optional<MockInterviewSession> findByIdAndCandidateUserId(Long id, Long candidateUserId);
}