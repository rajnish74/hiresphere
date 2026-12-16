package com.hiresphere.offer.repository;

import com.hiresphere.offer.entity.JobOffer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {
    Optional<JobOffer> findByApplicationId(Long applicationId);
    Optional<JobOffer> findByApplicationIdAndCompanyId(Long applicationId, Long companyId);
    Optional<JobOffer> findByApplicationIdAndCandidateUserId(Long applicationId, Long candidateUserId);
}