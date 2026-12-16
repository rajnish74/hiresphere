package com.hiresphere.outreach.repository;

import com.hiresphere.outreach.entity.OutreachEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OutreachEnrollmentRepository extends JpaRepository<OutreachEnrollment, Long> {
    List<OutreachEnrollment> findBySequenceIdOrderByCreatedAtDesc(Long sequenceId);
    Optional<OutreachEnrollment> findByIdAndRecruiterUserId(Long id, Long recruiterUserId);
    boolean existsBySequenceIdAndCandidateEmailIgnoreCase(Long sequenceId, String candidateEmail);
    List<OutreachEnrollment> findByStatusAndNextSendAtLessThanEqualOrderByNextSendAtAsc(String status, Instant now);
    List<OutreachEnrollment> findBySequenceIdAndStatusOrderByCreatedAtAsc(Long sequenceId, String status);
}