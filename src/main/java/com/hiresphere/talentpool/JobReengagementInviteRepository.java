package com.hiresphere.talentpool;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobReengagementInviteRepository extends JpaRepository<JobReengagementInvite, Long> {
    List<JobReengagementInvite> findAllByCompanyIdAndCandidateUserIdOrderByCreatedAtDesc(
            Long companyId, Long candidateUserId);
}