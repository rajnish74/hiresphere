package com.hiresphere.jobalert;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.config.EmailProperties;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.event.JobPublishedEvent;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.user.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobAlertService {

    private static final int MAX_ALERTS_PER_CANDIDATE = 10;

    private final JobAlertRepository alertRepository;
    private final JobRepository jobRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final InAppNotificationService inAppNotifications;
    private final JavaMailSender mailSender;
    private final EmailProperties emailProps;

    @Transactional(readOnly = true)
    public JobAlertDtos.JobAlertListResponse listMine(Long candidateUserId) {
        List<JobAlertDtos.JobAlertItem> items = alertRepository
                .findAllByCandidateUserIdOrderByCreatedAtDesc(candidateUserId)
                .stream()
                .map(JobAlertDtos.JobAlertItem::from)
                .toList();
        return new JobAlertDtos.JobAlertListResponse(items);
    }

    @Transactional
    public JobAlertDtos.JobAlertItem create(Long candidateUserId, JobAlertDtos.CreateJobAlertRequest req) {
        if (alertRepository.countByCandidateUserId(candidateUserId) >= MAX_ALERTS_PER_CANDIDATE) {
            throw new BadRequestException("You can save up to " + MAX_ALERTS_PER_CANDIDATE + " job alerts");
        }
        JobAlert alert = new JobAlert();
        alert.setCandidateUserId(candidateUserId);
        alert.setAlertName(req.alertName().trim());
        alert.setKeywords(clean(req.keywords()));
        alert.setLocation(clean(req.location()));
        alert.setWorkMode(cleanUpper(req.workMode()));
        alert.setMinSalaryAnnual(req.minSalaryAnnual());
        alert.setEmailEnabled(req.emailEnabled() == null || req.emailEnabled());
        alert.setActive(true);
        return JobAlertDtos.JobAlertItem.from(alertRepository.save(alert));
    }

    @Transactional
    public JobAlertDtos.JobAlertItem toggle(Long candidateUserId, Long alertId) {
        JobAlert alert = alertRepository.findByIdAndCandidateUserId(alertId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Job alert not found"));
        alert.setActive(!alert.isActive());
        return JobAlertDtos.JobAlertItem.from(alertRepository.save(alert));
    }

    @Transactional
    public void delete(Long candidateUserId, Long alertId) {
        JobAlert alert = alertRepository.findByIdAndCandidateUserId(alertId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Job alert not found"));
        alertRepository.delete(alert);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onJobPublished(JobPublishedEvent event) {
        Job job = jobRepository.findById(event.jobId()).orElse(null);
        if (job == null || job.isHidden()) return;

        String companyName = companyRepository.findById(job.getCompanyId())
                .map(c -> c.getName())
                .orElse("HireSphere Employer");

        String skillText = job.getSkills().stream()
                .map(s -> s.getName().toLowerCase())
                .collect(Collectors.joining(" "));
        String searchable = (safeLower(job.getTitle()) + " " + safeLower(job.getDescription()) + " " + skillText);

        List<JobAlert> activeAlerts = alertRepository.findAllByActiveTrue();
        Set<Long> notifiedCandidates = new HashSet<>();

        for (JobAlert alert : activeAlerts) {
            if (!matches(alert, job, searchable)) continue;

            alert.setMatchCount(alert.getMatchCount() + 1);
            alert.setLastMatchedAt(Instant.now());
            alertRepository.save(alert);

            if (!notifiedCandidates.add(alert.getCandidateUserId())) continue;

            inAppNotifications.create(
                    alert.getCandidateUserId(),
                    NotificationType.APPLICATION_STATUS_CHANGED,
                    "New job matches \"" + alert.getAlertName() + "\"",
                    job.getTitle() + " at " + companyName,
                    job.getLocation() != null ? job.getLocation() : "Check job details on HireSphere",
                    NotificationTarget.JOB,
                    job.getId()
            );

            if (alert.isEmailEnabled()) {
                userRepository.findById(alert.getCandidateUserId())
                        .ifPresent(u -> sendAlertEmail(u.getEmail(), u.getFullName(), alert.getAlertName(), job, companyName));
            }
        }
    }

    private boolean matches(JobAlert alert, Job job, String searchable) {
        if (alert.getKeywords() != null) {
            String[] tokens = alert.getKeywords().toLowerCase().split("[,\\s]+");
            boolean anyMatched = false;
            for (String token : tokens) {
                if (!token.isBlank() && searchable.contains(token.trim())) {
                    anyMatched = true;
                    break;
                }
            }
            if (!anyMatched) return false;
        }
        if (alert.getLocation() != null) {
            String jobLoc = safeLower(job.getLocation());
            if (!jobLoc.contains(alert.getLocation().toLowerCase())) return false;
        }
        if (alert.getWorkMode() != null && job.getWorkMode() != null) {
            if (!alert.getWorkMode().equalsIgnoreCase(job.getWorkMode().name())) return false;
        }
        if (alert.getMinSalaryAnnual() != null) {
            if (job.getSalaryMaxAnnual() == null
                    || job.getSalaryMaxAnnual().compareTo(alert.getMinSalaryAnnual()) < 0) {
                return false;
            }
        }
        return true;
    }

    private void sendAlertEmail(String to, String name, String alertName, Job job, String companyName) {
        if (!emailProps.enabled() || to == null || to.isBlank()) return;
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, "UTF-8");
            helper.setFrom(emailProps.from());
            helper.setTo(to);
            helper.setSubject("Job Alert: " + job.getTitle() + " at " + companyName);
            String link = emailProps.frontendUrl() + "/jobs/" + job.getId();
            String html = """
                    <div style="font-family:Arial,sans-serif;max-width:540px;margin:auto;color:#0f172a;">
                      <h2 style="color:#4f46e5;">New Job Match for "%s"</h2>
                      <p>Hi %s, a new role matching your saved alert was just published:</p>
                      <p><strong>%s</strong> at <strong>%s</strong><br/>Location: %s</p>
                      <p><a href="%s" style="display:inline-block;background:#4f46e5;color:#fff;padding:10px 18px;border-radius:8px;text-decoration:none;font-weight:bold;">View &amp; Apply</a></p>
                    </div>
                    """.formatted(
                    esc(alertName), esc(name), esc(job.getTitle()), esc(companyName),
                    esc(job.getLocation() != null ? job.getLocation() : "Flexible"), link
            );
            helper.setText(html, true);
            mailSender.send(mime);
        } catch (Exception e) {
            log.warn("Could not send job alert email to {}: {}", to, e.getMessage());
        }
    }

    private String clean(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private String cleanUpper(String s) {
        return (s == null || s.isBlank()) ? null : s.trim().toUpperCase();
    }

    private String safeLower(String s) {
        return s == null ? "" : s.toLowerCase();
    }

    private String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}