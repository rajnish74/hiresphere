package com.hiresphere.team;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WorkspaceAccessGuard {

    private final CompanyRepository companyRepository;
    private final CompanyTeamMemberRepository memberRepository;

    public CompanyMemberRole resolveRole(Long userId) {
        if (companyRepository.findByOwnerId(userId).isPresent()) {
            return CompanyMemberRole.OWNER;
        }
        return memberRepository.findFirstByUserIdAndStatus(userId, "ACTIVE")
                .map(CompanyTeamMember::getTeamRole)
                .orElse(CompanyMemberRole.OWNER);
    }

    public void requireManagerOrOwner(Long userId, String action) {
        if (resolveRole(userId) == CompanyMemberRole.INTERVIEWER) {
            throw new AppException(
                    HttpStatus.FORBIDDEN,
                    "Technical Interviewers cannot " + action + ". Ask a Hiring Manager or Workspace Owner."
            );
        }
    }
}