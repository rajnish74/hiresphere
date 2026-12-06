package com.hiresphere.talentpool;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyCandidateTagRepository extends JpaRepository<CompanyCandidateTag, Long> {
    List<CompanyCandidateTag> findAllByCompanyIdAndCandidateUserIdOrderByCreatedAtAsc(Long companyId, Long candidateUserId);
    Optional<CompanyCandidateTag> findByCompanyIdAndCandidateUserIdAndTagLabelIgnoreCase(
            Long companyId, Long candidateUserId, String tagLabel);
}