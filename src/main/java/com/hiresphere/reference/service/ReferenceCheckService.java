package com.hiresphere.reference.service;

import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.config.EmailProperties;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.reference.dto.CreateReferenceRequest;
import com.hiresphere.reference.dto.PublicReferenceFormDto;
import com.hiresphere.reference.dto.ReferenceCheckDto;
import com.hiresphere.reference.dto.SubmitReferenceResponseRequest;
import com.hiresphere.reference.entity.ReferenceCheck;
import com.hiresphere.reference.repository.ReferenceCheckRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferenceCheckService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ReferenceCheckRepository referenceRepository;
    private final JobApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final JavaMailSender mailSender;
    private final EmailProperties emailProperties;

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

    @Transactional(readOnly = true)
    public List<ReferenceCheckDto> listForRecruiter(Long recruiterUserId, Long applicationId) {
        Company company = requireCompany(recruiterUserId);
        applicationRepository.findByIdAndCompanyId(applicationId, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        return referenceRepository.findByApplicationIdAndCompanyIdOrderByCreatedAtDesc(applicationId, company.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public ReferenceCheckDto createRequest(Long recruiterUserId, Long applicationId, CreateReferenceRequest req) {
        Company company = requireCompany(recruiterUserId);
        JobApplication app = applicationRepository.findByIdAndCompanyId(applicationId, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        String email = req.refereeEmail().trim().toLowerCase();
        if (referenceRepository.existsByApplicationIdAndRefereeEmailIgnoreCase(app.getId(), email)) {
            throw new BadRequestException("A reference request has already been sent to this email for this candidate.");
        }

        ReferenceCheck entity = new ReferenceCheck();
        entity.setApplicationId(app.getId());
        entity.setCompanyId(company.getId());
        entity.setRecruiterUserId(recruiterUserId);
        entity.setCandidateName(app.getCandidateName());
        entity.setJobTitle(app.getJobTitle());
        entity.setCompanyName(company.getName());
        entity.setRefereeName(req.refereeName().trim());
        entity.setRefereeEmail(email);
        entity.setRelationship(req.relationship().trim());
        entity.setToken(generateSecureToken());
        entity.setStatus("PENDING");
        entity.setExpiresAt(Instant.now().plus(14, ChronoUnit.DAYS));

        ReferenceCheck saved = referenceRepository.save(entity);
        sendReferenceEmail(saved);
        return toDto(saved);
    }

    @Transactional
    public PublicReferenceFormDto getPublicForm(String token) {
        ReferenceCheck ref = referenceRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Reference check link not found"));

        if ("PENDING".equals(ref.getStatus()) && Instant.now().isAfter(ref.getExpiresAt())) {
            ref.setStatus("EXPIRED");
            referenceRepository.save(ref);
        }
        return toPublicDto(ref);
    }

    @Transactional
    public PublicReferenceFormDto submitPublicForm(String token, SubmitReferenceResponseRequest req) {
        ReferenceCheck ref = referenceRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Reference check link not found"));

        if ("COMPLETED".equals(ref.getStatus())) {
            throw new BadRequestException("This reference has already been submitted. Thank you!");
        }
        if (Instant.now().isAfter(ref.getExpiresAt()) || "EXPIRED".equals(ref.getStatus())) {
            ref.setStatus("EXPIRED");
            referenceRepository.save(ref);
            throw new BadRequestException("This reference link has expired.");
        }

        double avg = (req.technicalRating() + req.teamworkRating()
                + req.ownershipRating() + req.communicationRating()) / 4.0;

        ref.setTechnicalRating(req.technicalRating());
        ref.setTeamworkRating(req.teamworkRating());
        ref.setOwnershipRating(req.ownershipRating());
        ref.setCommunicationRating(req.communicationRating());
        ref.setOverallRating(Math.round(avg * 10.0) / 10.0);
        ref.setWouldRehire(req.wouldRehire());
        ref.setStrengths(req.strengths().trim());
        ref.setGrowthAreas(req.growthAreas() != null ? req.growthAreas().trim() : null);
        ref.setStatus("COMPLETED");
        ref.setSubmittedAt(Instant.now());

        return toPublicDto(referenceRepository.save(ref));
    }

    private void sendReferenceEmail(ReferenceCheck ref) {
        if (!emailProperties.enabled()) {
            log.info("Email disabled, skipping reference invite to {}", ref.getRefereeEmail());
            return;
        }
        String link = frontendBaseUrl.replaceAll("/+$", "") + "/references/" + ref.getToken();
        String subject = "Quick Reference Request for " + ref.getCandidateName() + " — " + ref.getCompanyName();
        String html = """
                <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; color: #0f172a; max-width: 600px; line-height: 1.6;">
                  <p>Hi <strong>%s</strong>,</p>
                  <p><strong>%s</strong> is evaluating <strong>%s</strong> for the <strong>%s</strong> role and listed you as a reference (%s).</p>
                  <p>Could you spare 60 seconds to share your structured feedback? No account or login is required:</p>
                  <p style="margin: 22px 0;">
                    <a href="%s" style="background: #4f46e5; color: #ffffff; padding: 12px 20px; border-radius: 10px; text-decoration: none; font-weight: 700; display: inline-block;">
                      Complete Reference Form &rarr;
                    </a>
                  </p>
                  <p style="font-size: 12px; color: #64748b;">This secure one-time link expires in 14 days.</p>
                </div>
                """.formatted(
                HtmlUtils.htmlEscape(ref.getRefereeName()),
                HtmlUtils.htmlEscape(ref.getCompanyName()),
                HtmlUtils.htmlEscape(ref.getCandidateName()),
                HtmlUtils.htmlEscape(ref.getJobTitle()),
                HtmlUtils.htmlEscape(ref.getRelationship()),
                link
        );

        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(msg, "UTF-8");
            helper.setFrom(emailProperties.from());
            helper.setTo(ref.getRefereeEmail());
            helper.setSubject(subject.replaceAll("[\\r\\n]+", " ").trim());
            helper.setText(html, true);
            mailSender.send(msg);
        } catch (Exception ex) {
            log.warn("Could not send reference email to {}: {}", ref.getRefereeEmail(), ex.getMessage());
        }
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new BadRequestException("Company profile required."));
    }

    private String generateSecureToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private ReferenceCheckDto toDto(ReferenceCheck r) {
        return new ReferenceCheckDto(
                r.getId(), r.getApplicationId(), r.getRefereeName(), r.getRefereeEmail(),
                r.getRelationship(), r.getToken(), r.getStatus(), r.getExpiresAt(),
                r.getTechnicalRating(), r.getTeamworkRating(), r.getOwnershipRating(),
                r.getCommunicationRating(), r.getOverallRating(), r.getWouldRehire(),
                r.getStrengths(), r.getGrowthAreas(), r.getSubmittedAt(), r.getCreatedAt()
        );
    }

    private PublicReferenceFormDto toPublicDto(ReferenceCheck r) {
        return new PublicReferenceFormDto(
                r.getCandidateName(), r.getJobTitle(), r.getCompanyName(),
                r.getRefereeName(), r.getRelationship(), r.getStatus(),
                r.getExpiresAt(), r.getSubmittedAt()
        );
    }
}