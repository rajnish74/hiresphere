package com.hiresphere.webhook;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDelivery, Long> {

    List<WebhookDelivery> findTop25ByEndpointIdOrderByCreatedAtDesc(Long endpointId);

    List<WebhookDelivery> findTop25ByStatusAndNextRetryAtBeforeOrderByNextRetryAtAsc(
            WebhookDelivery.Status status, Instant now);

    Optional<WebhookDelivery> findByIdAndCompanyId(Long id, Long companyId);
}