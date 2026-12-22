package com.hiresphere.subscription.repository;

import com.hiresphere.subscription.entity.BillingWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillingWebhookEventRepository extends JpaRepository<BillingWebhookEvent, Long> {
    boolean existsByEventId(String eventId);
}
