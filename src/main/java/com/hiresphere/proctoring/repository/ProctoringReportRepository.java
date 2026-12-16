package com.hiresphere.proctoring.repository;

import com.hiresphere.proctoring.entity.ProctoringReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProctoringReportRepository extends JpaRepository<ProctoringReport, Long> {
    Optional<ProctoringReport> findByAssignmentId(Long assignmentId);
    List<ProctoringReport> findByTestIdAndAssignmentIdNot(Long testId, Long assignmentId);
}