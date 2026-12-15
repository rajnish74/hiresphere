package com.hiresphere.brand.repository;

import com.hiresphere.brand.entity.CompanyCareerPage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CompanyCareerPageRepository extends JpaRepository<CompanyCareerPage, Long> {

    Optional<CompanyCareerPage> findByCompanyId(Long companyId);

    Optional<CompanyCareerPage> findBySlugAndPublishedTrue(String slug);

    boolean existsBySlugAndCompanyIdNot(String slug, Long companyId);

    boolean existsBySlug(String slug);
}