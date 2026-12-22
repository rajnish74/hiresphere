
package com.hiresphere.team;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.config.EmailProperties;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.subscription.service.SubscriptionService;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyTeamService {

    private final CompanyTeamMemberRepository memberRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final JavaMailSender mailSender;
    private final EmailProperties emailProps;
    private final ApplicationEventPublisher eventPublisher;

    private final SubscriptionService subscriptionService;

    @Transactional
    public TeamDtos.TeamSummaryResponse getTeam(Long userId) {
        autoActivatePendingForUser(userId);

        Company company = companyRepository.findByOwnerId(userId).orElse(null);
        CompanyMemberRole myRole = CompanyMemberRole.OWNER;

        if (company == null) {
            CompanyTeamMember membership = memberRepository.findFirstByUserIdAndStatus(userId, "ACTIVE")
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "No company workspace found"));
            company = companyRepository.findById(membership.getCompanyId())
                    .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Company not found"));
            myRole = membership.getTeamRole();
        }

        List<TeamDtos.TeamMemberItem> members = new ArrayList<>();
        User owner = userRepository.findById(company.getOwnerId()).orElse(null);
        if (owner != null) {
            members.add(new TeamDtos.TeamMemberItem(
                    0L,
                    owner.getEmail(),
                    owner.getFullName(),
                    CompanyMemberRole.OWNER,
                    "ACTIVE",
                    company.getCreatedAt(),
                    company.getCreatedAt()
            ));
        }

        for (CompanyTeamMember m : memberRepository.findAllByCompanyIdOrderByCreatedAtAsc(company.getId())) {
            members.add(new TeamDtos.TeamMemberItem(
                    m.getId(),
                    m.getMemberEmail(),
                    m.getMemberName() != null ? m.getMemberName() : m.getMemberEmail(),
                    m.getTeamRole(),
                    m.getStatus(),
                    m.getCreatedAt(),
                    m.getAcceptedAt()
            ));
        }

        return new TeamDtos.TeamSummaryResponse(company.getId(), company.getName(), myRole, members);
    }

    @Transactional
    public void autoActivatePendingForUser(Long userId) {
        if (companyRepository.findByOwnerId(userId).isPresent()) return;
        if (memberRepository.findFirstByUserIdAndStatus(userId, "ACTIVE").isPresent()) return;

        userRepository.findById(userId).ifPresent(user ->
                memberRepository.findFirstByMemberEmailIgnoreCaseAndStatus(user.getEmail(), "PENDING")
                        .ifPresent(pending -> {
                            pending.setUserId(user.getId());
                            pending.setMemberName(user.getFullName());
                            pending.setStatus("ACTIVE");
                            pending.setAcceptedAt(Instant.now());
                            pending.setInviteToken(null);
                            memberRepository.save(pending);
                        })
        );
    }


    @Transactional
    public TeamDtos.TeamMemberItem inviteMember(Long ownerUserId, TeamDtos.InviteMemberRequest req) {
        Company company = requireOwnerCompany(ownerUserId);

        if (req.role() == CompanyMemberRole.OWNER) {
            throw new BadRequestException("Cannot invite another user as OWNER");
        }

        String email = req.email().trim().toLowerCase();

        User owner = userRepository.findById(ownerUserId).orElse(null);

        if (owner != null && owner.getEmail().equalsIgnoreCase(email)) {
            throw new BadRequestException("You are already the workspace owner");
        }

        if (memberRepository.findByCompanyIdAndMemberEmailIgnoreCase(
                company.getId(), email
        ).isPresent()) {
            throw new AppException(
                    HttpStatus.CONFLICT,
                    "This email is already invited or in your team"
            );
        }

        subscriptionService.assertCanAddSeat(company.getId());

        User existingUser = userRepository.findByEmail(email).orElse(null);

        CompanyTeamMember m = new CompanyTeamMember();
        m.setCompanyId(company.getId());
        m.setMemberEmail(email);
        m.setTeamRole(req.role());
        m.setInvitedByUserId(ownerUserId);
        m.setCreatedAt(Instant.now());

        if (existingUser != null) {
            m.setUserId(existingUser.getId());
            m.setMemberName(existingUser.getFullName());
            m.setStatus("ACTIVE");
            m.setAcceptedAt(Instant.now());
        } else {
            m.setStatus("PENDING");
            m.setInviteToken(UUID.randomUUID().toString().replace("-", ""));
        }

        CompanyTeamMember saved = memberRepository.save(m);

        sendInviteEmail(
                email,
                company.getName(),
                req.role(),
                saved.getInviteToken()
        );

        return new TeamDtos.TeamMemberItem(
                saved.getId(),
                saved.getMemberEmail(),
                saved.getMemberName() != null
                        ? saved.getMemberName()
                        : saved.getMemberEmail(),
                saved.getTeamRole(),
                saved.getStatus(),
                saved.getCreatedAt(),
                saved.getAcceptedAt()
        );
    }

    @Transactional
    public TeamDtos.TeamSummaryResponse acceptInvite(Long userId, String token) {
        CompanyTeamMember member = memberRepository.findByInviteToken(token.trim())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Invalid or already used invite link"));

        if (!"PENDING".equals(member.getStatus())) {
            throw new AppException(HttpStatus.CONFLICT, "This invitation has already been accepted");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User account not found"));

        if (!user.getEmail().equalsIgnoreCase(member.getMemberEmail())) {
            throw new AppException(HttpStatus.FORBIDDEN,
                    "Please sign in with " + member.getMemberEmail() + " to accept this invite");
        }

        member.setUserId(user.getId());
        member.setMemberName(user.getFullName());
        member.setStatus("ACTIVE");
        member.setAcceptedAt(Instant.now());
        member.setInviteToken(null);
        memberRepository.save(member);

        return getTeam(userId);
    }

    @Transactional
    public TeamDtos.TeamMemberItem updateRole(Long ownerUserId, Long memberId, CompanyMemberRole newRole) {
        Company company = requireOwnerCompany(ownerUserId);
        if (newRole == CompanyMemberRole.OWNER) {
            throw new BadRequestException("Cannot promote member to OWNER");
        }
        CompanyTeamMember m = memberRepository.findByIdAndCompanyId(memberId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Team member not found"));
        m.setTeamRole(newRole);
        CompanyTeamMember saved = memberRepository.save(m);

        if (m.getUserId() != null) {
            eventPublisher.publishEvent(
                    new com.hiresphere.notification.event.InAppNotificationCreatedEvent(m.getUserId())
            );
        }

        return new TeamDtos.TeamMemberItem(
                saved.getId(),
                saved.getMemberEmail(),
                saved.getMemberName() != null ? saved.getMemberName() : saved.getMemberEmail(),
                saved.getTeamRole(),
                saved.getStatus(),
                saved.getCreatedAt(),
                saved.getAcceptedAt()
        );
    }

    @Transactional
    public void removeMember(Long ownerUserId, Long memberId) {
        Company company = requireOwnerCompany(ownerUserId);
        CompanyTeamMember m = memberRepository.findByIdAndCompanyId(memberId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Team member not found"));

        memberRepository.delete(m);

        if (m.getUserId() != null) {
            eventPublisher.publishEvent(
                    new com.hiresphere.notification.event.InAppNotificationCreatedEvent(m.getUserId())
            );
        }
    }

    private Company requireOwnerCompany(Long ownerUserId) {
        return companyRepository.findByOwnerId(ownerUserId)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Only the workspace owner can manage team members"));
    }

    private void sendInviteEmail(String to, String companyName, CompanyMemberRole role, String token) {
        if (!emailProps.enabled() || to == null || to.isBlank()) return;
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            helper.setFrom(emailProps.from());
            helper.setTo(to);
            helper.setSubject("You're invited to join " + companyName + " on HireSphere");
            String link = token != null
                    ? emailProps.frontendUrl() + "/recruiter/accept-invite?token=" + token
                    : emailProps.frontendUrl() + "/login";
            String roleLabel = role == CompanyMemberRole.HIRING_MANAGER ? "Hiring Manager" : "Technical Interviewer";
            String html = """
                    <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f172a;line-height:1.6;">
                      <h2 style="color:#4f46e5;">Welcome to %s's Hiring Team</h2>
                      <p>You have been added to <strong>HireSphere</strong> as a <strong>%s</strong>.</p>
                      <p>Simply sign in or register with <strong>%s</strong> (Recruiter role) to automatically access the workspace:</p>
                      <p><a href="%s" style="display:inline-block;background:#4f46e5;color:#fff;padding:10px 18px;border-radius:8px;text-decoration:none;font-weight:bold;">Open HireSphere Workspace</a></p>
                    </div>
                    """.formatted(esc(companyName), roleLabel, esc(to), link);
            helper.setText(html, true);
            mailSender.send(mime);
        } catch (Exception e) {
            log.warn("Could not send team invite email to {}: {}", to, e.getMessage());
        }
    }

    private String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
