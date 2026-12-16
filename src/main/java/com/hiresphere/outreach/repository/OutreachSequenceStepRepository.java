package com.hiresphere.outreach.repository;

import com.hiresphere.outreach.entity.OutreachSequenceStep;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutreachSequenceStepRepository extends JpaRepository<OutreachSequenceStep, Long> {
    List<OutreachSequenceStep> findBySequenceIdOrderByStepOrderAsc(Long sequenceId);
}