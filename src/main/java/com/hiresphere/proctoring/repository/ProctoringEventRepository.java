package com.hiresphere.proctoring.repository;

import com.hiresphere.proctoring.entity.ProctoringEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProctoringEventRepository extends JpaRepository<ProctoringEvent, Long> {
    List<ProctoringEvent> findByAssignmentIdOrderByOccurredAtDesc(Long assignmentId);
}