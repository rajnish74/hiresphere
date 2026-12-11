package com.hiresphere.webhook;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WebhookEndpointRepository extends JpaRepository<WebhookEndpoint, Long> {

    List<WebhookEndpoint> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<WebhookEndpoint> findByCompanyIdAndActiveTrue(Long companyId);

    Optional<WebhookEndpoint> findByIdAndCompanyId(Long id, Long companyId);
}