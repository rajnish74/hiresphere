package com.hiresphere.reference.repository;

import com.hiresphere.reference.entity.ReferenceCheck;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReferenceCheckRepository extends JpaRepository<ReferenceCheck, Long> {

    List<ReferenceCheck> findByApplicationIdAndCompanyIdOrderByCreatedAtDesc(Long applicationId, Long companyId);

    Optional<ReferenceCheck> findByToken(String token);

    boolean existsByApplicationIdAndRefereeEmailIgnoreCase(Long applicationId, String refereeEmail);
}