package com.hiresphere.outreach.repository;

import com.hiresphere.outreach.entity.OutreachDeliveryLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutreachDeliveryLogRepository extends JpaRepository<OutreachDeliveryLog, Long> {
    long countBySequenceIdAndStatus(Long sequenceId, String status);
    List<OutreachDeliveryLog> findBySequenceIdOrderBySentAtDesc(Long sequenceId);
}