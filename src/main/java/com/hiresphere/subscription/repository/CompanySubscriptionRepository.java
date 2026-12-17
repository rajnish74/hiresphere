package com.hiresphere.subscription.repository;

import com.hiresphere.subscription.entity.CompanySubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanySubscriptionRepository extends JpaRepository<CompanySubscription, Long> {
    Optional<CompanySubscription> findByCompanyId(Long companyId);
}