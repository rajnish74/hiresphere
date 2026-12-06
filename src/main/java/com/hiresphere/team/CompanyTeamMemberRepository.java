package com.hiresphere.team;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompanyTeamMemberRepository extends JpaRepository<CompanyTeamMember, Long> {
    List<CompanyTeamMember> findAllByCompanyIdOrderByCreatedAtAsc(Long companyId);
    Optional<CompanyTeamMember> findByIdAndCompanyId(Long id, Long companyId);
    Optional<CompanyTeamMember> findByCompanyIdAndMemberEmailIgnoreCase(Long companyId, String memberEmail);
    Optional<CompanyTeamMember> findByInviteToken(String inviteToken);
    Optional<CompanyTeamMember> findFirstByUserIdAndStatus(Long userId, String status);
    Optional<CompanyTeamMember> findFirstByMemberEmailIgnoreCaseAndStatus(String memberEmail, String status);
}