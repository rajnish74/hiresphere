package com.hiresphere.brand.repository;

import com.hiresphere.brand.entity.CompanyReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyReviewRepository extends JpaRepository<CompanyReview, Long> {

    List<CompanyReview> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<CompanyReview> findByCompanyIdAndAuthorUserId(Long companyId, Long authorUserId);

    Optional<CompanyReview> findByIdAndCompanyId(Long id, Long companyId);
}