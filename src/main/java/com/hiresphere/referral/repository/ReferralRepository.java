package com.hiresphere.referral.repository;

import com.hiresphere.referral.entity.Referral;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReferralRepository extends JpaRepository<Referral, Long> {

    List<Referral> findByReferrerUserIdOrderByCreatedAtDesc(Long referrerUserId);

    Optional<Referral> findByReferralCode(String referralCode);

    boolean existsByReferrerUserIdAndJobIdAndCandidateEmailIgnoreCase(
            Long referrerUserId, Long jobId, String candidateEmail);
}