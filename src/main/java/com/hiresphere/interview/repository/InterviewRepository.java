package com.hiresphere.interview.repository;

import com.hiresphere.interview.entity.Interview;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    @EntityGraph(attributePaths = "slots")
    List<Interview> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);

    @EntityGraph(attributePaths = "slots")
    List<Interview> findByRecruiterUserIdOrderByCreatedAtDesc(Long recruiterUserId);

    @EntityGraph(attributePaths = "slots")
    List<Interview> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);

    @EntityGraph(attributePaths = "slots")
    Optional<Interview> findByIdAndRecruiterUserId(Long id, Long recruiterUserId);

    @EntityGraph(attributePaths = "slots")
    Optional<Interview> findByIdAndCandidateUserId(Long id, Long candidateUserId);

    @EntityGraph(attributePaths = "slots")
    Optional<Interview> findWithSlotsById(Long id);

    @EntityGraph(attributePaths = "slots")
    Optional<Interview> findByRoomCode(String roomCode);
}