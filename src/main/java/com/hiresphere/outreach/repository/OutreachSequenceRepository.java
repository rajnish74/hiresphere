package com.hiresphere.outreach.repository;

import com.hiresphere.outreach.entity.OutreachSequence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OutreachSequenceRepository extends JpaRepository<OutreachSequence, Long> {
    List<OutreachSequence> findByRecruiterUserIdOrderByCreatedAtDesc(Long recruiterUserId);
    Optional<OutreachSequence> findByIdAndRecruiterUserId(Long id, Long recruiterUserId);
}