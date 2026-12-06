package com.hiresphere.bulkops;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyEmailTemplateRepository extends JpaRepository<CompanyEmailTemplate, Long> {
    List<CompanyEmailTemplate> findAllByCompanyIdOrderByCreatedAtDesc(Long companyId);
    Optional<CompanyEmailTemplate> findByIdAndCompanyId(Long id, Long companyId);
    long countByCompanyId(Long companyId);
}