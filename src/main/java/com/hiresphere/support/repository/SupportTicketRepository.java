package com.hiresphere.support.repository;

import com.hiresphere.support.entity.SupportTicket;
import com.hiresphere.support.entity.SupportTicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    List<SupportTicket> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);

    List<SupportTicket> findTop100ByOrderByCreatedAtDesc();

    List<SupportTicket> findTop100ByStatusOrderByCreatedAtDesc(SupportTicketStatus status);

    long countByStatus(SupportTicketStatus status);

    long countByStatusIn(Collection<SupportTicketStatus> statuses);
}
