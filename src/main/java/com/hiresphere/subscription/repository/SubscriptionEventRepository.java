package com.hiresphere.subscription.repository;

import com.hiresphere.subscription.entity.SubscriptionEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubscriptionEventRepository extends JpaRepository<SubscriptionEvent, Long> {
    List<SubscriptionEvent> findTop10ByCompanyIdOrderByCreatedAtDesc(Long companyId);
}