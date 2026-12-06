package com.hiresphere.talentpool;

import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.config.EmailProperties;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TalentPoolService {

    private final CompanyCandidateTagRepository tagRepository;
    private final JobReengagementInviteRepository inviteRepository;
    private final CompanyRepository companyRepository;
    private final JobRepository jobRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService inAppNotifications;
    private final JavaMailSender mailSender;
    private final EmailProperties emailProps;
    private final JobApplicationRepository applicationRepository;

    @Transactional(readOnly = true)
    public TalentPoolDtos.CandidateTalentPoolResponse getForCandidate(Long recruiterUserId, Long candidateUserId) {
        Company company = requireCompany(recruiterUserId);
        List<String> tags = tagRepository
                .findAllByCompanyIdAndCandidateUserIdOrderByCreatedAtAsc(company.getId(), candidateUserId)
                .stream()
                .map(CompanyCandidateTag::getTagLabel)
                .toList();
        List<TalentPoolDtos.InviteItem> invites = inviteRepository
                .findAllByCompanyIdAndCandidateUserIdOrderByCreatedAtDesc(company.getId(), candidateUserId)
                .stream()
                .map(TalentPoolDtos.InviteItem::from)
                .toList();
        return new TalentPoolDtos.CandidateTalentPoolResponse(candidateUserId, tags, invites);
    }

    @Transactional
    public TalentPoolDtos.CandidateTalentPoolResponse addTag(
            Long recruiterUserId, Long candidateUserId, String rawTag
    ) {
        Company company = requireCompany(recruiterUserId);
        String cleanTag = rawTag.trim();
        if (tagRepository.findByCompanyIdAndCandidateUserIdAndTagLabelIgnoreCase(
                company.getId(), candidateUserId, cleanTag).isEmpty()) {
            CompanyCandidateTag tag = new CompanyCandidateTag();
            tag.setCompanyId(company.getId());
            tag.setCandidateUserId(candidateUserId);
            tag.setTagLabel(cleanTag);
            tagRepository.save(tag);
        }
        return getForCandidate(recruiterUserId, candidateUserId);
    }

    @Transactional
    public TalentPoolDtos.CandidateTalentPoolResponse removeTag(
            Long recruiterUserId, Long candidateUserId, String rawTag
    ) {
        Company company = requireCompany(recruiterUserId);
        tagRepository.findByCompanyIdAndCandidateUserIdAndTagLabelIgnoreCase(
                        company.getId(), candidateUserId, rawTag.trim())
                .ifPresent(tagRepository::delete);
        return getForCandidate(recruiterUserId, candidateUserId);
    }

    @Transactional
    public TalentPoolDtos.InviteItem sendInvite(
            Long recruiterUserId, Long candidateUserId, TalentPoolDtos.SendInviteRequest req
    ) {
        Company company = requireCompany(recruiterUserId);
        Job job = jobRepository.findByIdAndCompanyId(req.jobId(), company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Job not found for your company"));

        if (applicationRepository.existsByJobIdAndCandidateUserId(job.getId(), candidateUserId)) {
            throw new AppException(HttpStatus.CONFLICT, "Candidate has already applied to this opening");
        }

        if (job.getStatus() != JobStatus.PUBLISHED) {
            throw new AppException(HttpStatus.CONFLICT, "Only published jobs can be used for candidate invites");
        }

        User candidate = userRepository.findById(candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Candidate not found"));

        String note = (req.message() != null && !req.message().isBlank())
                ? req.message().trim()
                : "We were impressed by your profile and would love for you to apply for this opening!";

        JobReengagementInvite invite = new JobReengagementInvite();
        invite.setCompanyId(company.getId());
        invite.setCandidateUserId(candidateUserId);
        invite.setJobId(job.getId());
        invite.setJobTitle(job.getTitle());
        invite.setMessage(note);
        invite.setInvitedByUserId(recruiterUserId);
        JobReengagementInvite saved = inviteRepository.save(invite);

        inAppNotifications.create(
                candidateUserId,
                NotificationType.APPLICATION_STATUS_CHANGED,
                company.getName() + " invited you to apply!",
                job.getTitle(),
                note,
                NotificationTarget.JOB,
                job.getId()
        );

        sendInviteEmail(candidate.getEmail(), candidate.getFullName(), company.getName(), job, note);
        return TalentPoolDtos.InviteItem.from(saved);
    }

    private void sendInviteEmail(String to, String candidateName, String companyName, Job job, String note) {
        if (!emailProps.enabled() || to == null || to.isBlank()) return;
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            helper.setFrom(emailProps.from());
            helper.setTo(to);
            helper.setSubject("Direct Invite: Apply for " + job.getTitle() + " at " + companyName);
            String link = emailProps.frontendUrl() + "/jobs/" + job.getId();
            String html = """
                    <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f172a;line-height:1.6;">
                      <h2 style="color:#4f46e5;">You're Invited to Apply!</h2>
                      <p>Hi %s,</p>
                      <p>The hiring team at <strong>%s</strong> spotted your profile in their Talent Pool and invited you to apply for <strong>%s</strong>.</p>
                      <blockquote style="margin:14px 0;padding:12px 16px;background:#f8fafc;border-left:4px solid #4f46e5;color:#334155;">%s</blockquote>
                      <p><a href="%s" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:10px 18px;border-radius:8px;text-decoration:none;font-weight:bold;">View Role &amp; Apply</a></p>
                    </div>
                    """.formatted(esc(candidateName), esc(companyName), esc(job.getTitle()), esc(note), link);
            helper.setText(html, true);
            mailSender.send(mime);
        } catch (Exception e) {
            log.warn("Could not send talent pool invite email to {}: {}", to, e.getMessage());
        }
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Company profile required"));
    }

    private String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}