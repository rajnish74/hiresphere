package com.hiresphere.bulkops;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.config.EmailProperties;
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

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class BulkOpsService {

    private final CompanyEmailTemplateRepository templateRepository;
    private final CompanyRepository companyRepository;
    private final JobApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService inAppNotifications;
    private final JavaMailSender mailSender;
    private final EmailProperties emailProps;

    @Transactional
    public BulkOpsDtos.TemplateListResponse listTemplates(Long recruiterUserId) {
        Company company = requireCompany(recruiterUserId);
        if (templateRepository.countByCompanyId(company.getId()) == 0) {
            seedDefaults(company.getId());
        }
        List<BulkOpsDtos.TemplateItem> items = templateRepository
                .findAllByCompanyIdOrderByCreatedAtDesc(company.getId())
                .stream()
                .map(BulkOpsDtos.TemplateItem::from)
                .toList();
        return new BulkOpsDtos.TemplateListResponse(items);
    }

    @Transactional
    public BulkOpsDtos.TemplateItem createTemplate(Long recruiterUserId, BulkOpsDtos.SaveTemplateRequest req) {
        Company company = requireCompany(recruiterUserId);
        CompanyEmailTemplate t = new CompanyEmailTemplate();
        t.setCompanyId(company.getId());
        t.setName(req.name().trim());
        t.setSubject(req.subject().trim());
        t.setBody(req.body().trim());
        t.setCategory(req.category() != null && !req.category().isBlank()
                ? req.category().trim().toUpperCase() : "GENERAL");
        t.setCreatedAt(Instant.now());
        t.setUpdatedAt(Instant.now());
        return BulkOpsDtos.TemplateItem.from(templateRepository.save(t));
    }

    @Transactional
    public void deleteTemplate(Long recruiterUserId, Long templateId) {
        Company company = requireCompany(recruiterUserId);
        CompanyEmailTemplate t = templateRepository.findByIdAndCompanyId(templateId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Template not found"));
        templateRepository.delete(t);
    }

    @Transactional
    public BulkOpsDtos.BulkStageResponse bulkMoveStage(Long recruiterUserId, BulkOpsDtos.BulkStageRequest req) {
        if (req.targetStatus() == ApplicationStatus.WITHDRAWN) {
            throw new BadRequestException("Recruiters cannot move candidates to WITHDRAWN");
        }
        Company company = requireCompany(recruiterUserId);
        int updated = 0;
        int skipped = 0;
        String cleanNote = (req.note() != null && !req.note().isBlank()) ? req.note().trim() : null;

        for (Long appId : req.applicationIds()) {
            JobApplication app = applicationRepository.findByIdAndCompanyId(appId, company.getId()).orElse(null);
            if (app == null || !app.getStatus().canMoveTo(req.targetStatus())) {
                skipped++;
                continue;
            }
            app.transitionTo(req.targetStatus(), recruiterUserId, cleanNote);
            applicationRepository.save(app);

            inAppNotifications.create(
                    app.getCandidateUserId(),
                    NotificationType.APPLICATION_STATUS_CHANGED,
                    "Application update: " + app.getJobTitle(),
                    app.getCompanyName() + " moved your application to " + req.targetStatus().name(),
                    cleanNote,
                    NotificationTarget.APPLICATION,
                    app.getId()
            );
            updated++;
        }
        return new BulkOpsDtos.BulkStageResponse(updated, skipped);
    }

    @Transactional(readOnly = true)
    public BulkOpsDtos.BulkEmailResponse bulkSendEmail(Long recruiterUserId, BulkOpsDtos.BulkEmailRequest req) {
        Company company = requireCompany(recruiterUserId);
        int sent = 0;
        int skipped = 0;

        for (Long appId : req.applicationIds()) {
            JobApplication app = applicationRepository.findByIdAndCompanyId(appId, company.getId()).orElse(null);
            if (app == null) {
                skipped++;
                continue;
            }
            User candidate = userRepository.findById(app.getCandidateUserId()).orElse(null);
            if (candidate == null || candidate.getEmail() == null) {
                skipped++;
                continue;
            }

            String subject = interpolate(req.subject(), app);
            String bodyText = interpolate(req.body(), app);
            if (deliverEmail(candidate.getEmail(), subject, bodyText, app.getCompanyName())) {
                sent++;
            } else {
                skipped++;
            }
        }
        return new BulkOpsDtos.BulkEmailResponse(sent, skipped);
    }

    private String interpolate(String raw, JobApplication app) {
        return raw
                .replace("{{candidateName}}", app.getCandidateName() != null ? app.getCandidateName() : "Candidate")
                .replace("{{jobTitle}}", app.getJobTitle() != null ? app.getJobTitle() : "the role")
                .replace("{{companyName}}", app.getCompanyName() != null ? app.getCompanyName() : "our team");
    }

    private boolean deliverEmail(String to, String subject, String bodyText, String companyName) {
        if (!emailProps.enabled()) return true;
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            helper.setFrom(emailProps.from());
            helper.setTo(to);
            helper.setSubject(subject);
            String htmlBody = esc(bodyText).replace("\n", "<br/>");
            String html = """
                    <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f172a;line-height:1.6;">
                      <p>%s</p>
                      <hr style="border:none;border-top:1px solid #e2e8f0;margin:20px 0;"/>
                      <p style="font-size:12px;color:#64748b;">Sent by %s via HireSphere</p>
                    </div>
                    """.formatted(htmlBody, esc(companyName));
            helper.setText(html, true);
            mailSender.send(mime);
            return true;
        } catch (Exception e) {
            log.warn("Bulk email failed for {}: {}", to, e.getMessage());
            return false;
        }
    }

    private void seedDefaults(Long companyId) {
        saveSeed(companyId, "Shortlist Invitation", "SHORTLIST",
                "You're shortlisted for {{jobTitle}} at {{companyName}}!",
                "Hi {{candidateName}},\n\nGreat news! Our hiring team reviewed your profile and shortlisted you for the {{jobTitle}} role at {{companyName}}.\n\nWe will share the next round details shortly on HireSphere.\n\nBest regards,\n{{companyName}} Hiring Team");
        saveSeed(companyId, "Interview Follow-up", "INTERVIEW",
                "Next steps for {{jobTitle}} at {{companyName}}",
                "Hi {{candidateName}},\n\nThank you for your interest in {{jobTitle}} at {{companyName}}. Please check your HireSphere Applications drawer to confirm your upcoming interview slot.\n\nWarm regards,\n{{companyName}} Hiring Team");
        saveSeed(companyId, "Thoughtful Rejection", "REJECTION",
                "Update on your {{jobTitle}} application at {{companyName}}",
                "Hi {{candidateName}},\n\nThank you for taking the time to apply for {{jobTitle}} at {{companyName}}. After careful consideration, we are moving forward with other candidates for this specific opening.\n\nWe appreciate your effort and encourage you to stay connected for future openings.\n\nBest wishes,\n{{companyName}} Hiring Team");
    }

    private void saveSeed(Long companyId, String name, String category, String subject, String body) {
        CompanyEmailTemplate t = new CompanyEmailTemplate();
        t.setCompanyId(companyId);
        t.setName(name);
        t.setCategory(category);
        t.setSubject(subject);
        t.setBody(body);
        templateRepository.save(t);
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Company profile required"));
    }

    private String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}