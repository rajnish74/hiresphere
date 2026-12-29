package com.hiresphere.outreach.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.notification.service.EmailService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Slf4j
@Tag(name = "Public Outreach Reply", description = "One-click candidate reply portal for recruiter outreach emails")
@RestController
@RequestMapping("/api/v1/public/outreach/reply")
@RequiredArgsConstructor
public class PublicOutreachReplyController {

    private final JdbcTemplate jdbc;
    private final EmailService emailService;

    public record ReplyContextDto(
            String candidateName,
            String companyName,
            String jobTitle,
            String sequenceName,
            boolean alreadyReplied,
            String existingReply,
            Instant repliedAt
    ) {}

    public record SubmitReplyRequest(@NotBlank String message) {}

    private record EnrollmentMeta(
            Long enrollmentId,
            String candidateName,
            String candidateEmail,
            String companyName,
            String jobTitle,
            String sequenceName,
            String recruiterEmail,
            String existingReply,
            Instant repliedAt
    ) {}

    @Operation(summary = "Load outreach invite details for candidate reply page")
    @RateLimit(RateLimitPolicy.PUBLIC)
    @GetMapping("/{token}")
    public ApiResponse<ReplyContextDto> getContext(@PathVariable String token) {
        EnrollmentMeta meta = findByToken(token);
        return ApiResponse.ok(new ReplyContextDto(
                meta.candidateName(),
                meta.companyName(),
                meta.jobTitle(),
                meta.sequenceName(),
                meta.repliedAt() != null,
                meta.existingReply(),
                meta.repliedAt()
        ));
    }

    @Operation(summary = "Submit candidate reply, auto-stop follow-up steps, and alert recruiter")
    @RateLimit(RateLimitPolicy.PUBLIC)
    @PostMapping("/{token}")
    @Transactional
    public ApiResponse<ReplyContextDto> submitReply(
            @PathVariable String token,
            @Valid @RequestBody SubmitReplyRequest req) {
        EnrollmentMeta meta = findByToken(token);
        String cleanMsg = req.message().trim();
        if (cleanMsg.length() > 2000) {
            cleanMsg = cleanMsg.substring(0, 2000);
        }

        Instant now = Instant.now();
        jdbc.update("""
                UPDATE outreach_enrollments
                SET status = 'REPLIED',
                    reply_message = ?,
                    replied_at = ?,
                    next_send_at = NULL,
                    updated_at = ?
                WHERE id = ?
                """, cleanMsg, Timestamp.from(now), Timestamp.from(now), meta.enrollmentId());

        // Notify recruiter by email immediately
        try {
            if (meta.recruiterEmail() != null && !meta.recruiterEmail().isBlank()) {
                String html = """
                        <p style="margin:0 0 12px;"><strong>%s</strong> (%s) replied to your <strong>%s</strong> outreach sequence for <strong>%s</strong>:</p>
                        <div style="border-left:4px solid #4f46e5;background:#eef2ff;padding:12px 16px;border-radius:0 8px 8px 0;margin:14px 0;color:#1e293b;">%s</div>
                        <p style="margin:12px 0 0;font-size:12px;color:#64748b;">Follow-up steps for this candidate have been automatically paused. View full thread in Recruiter Portal &rarr; Outreach.</p>
                        """.formatted(
                        HtmlUtils.htmlEscape(meta.candidateName()),
                        HtmlUtils.htmlEscape(meta.candidateEmail()),
                        HtmlUtils.htmlEscape(meta.sequenceName()),
                        HtmlUtils.htmlEscape(meta.jobTitle()),
                        HtmlUtils.htmlEscape(cleanMsg).replace("\n", "<br/>")
                );
                emailService.sendRawHtml(
                        meta.recruiterEmail(),
                        "Candidate Reply: " + meta.candidateName() + " (" + meta.jobTitle() + ")",
                        html,
                        "outreach-reply-recruiter"
                );
            }
        } catch (Exception e) {
            log.warn("Could not send recruiter reply alert email: {}", e.getMessage());
        }

        return ApiResponse.ok(
                "Reply sent to " + meta.companyName() + "!",
                new ReplyContextDto(
                        meta.candidateName(),
                        meta.companyName(),
                        meta.jobTitle(),
                        meta.sequenceName(),
                        true,
                        cleanMsg,
                        now
                )
        );
    }

    private EnrollmentMeta findByToken(String token) {
        if (token == null || token.isBlank()) {
            throw new AppException(HttpStatus.NOT_FOUND, "Invalid reply link.");
        }
        List<EnrollmentMeta> rows = jdbc.query("""
                SELECT e.id, e.candidate_name, e.candidate_email, c.name AS company_name,
                       s.job_title, s.name AS sequence_name, u.email AS recruiter_email,
                       e.reply_message, e.replied_at
                FROM outreach_enrollments e
                JOIN outreach_sequences s ON s.id = e.sequence_id
                JOIN companies c ON c.id = s.company_id
                JOIN users u ON u.id = e.recruiter_user_id
                WHERE e.reply_token = ?
                """, (rs, i) -> {
            Timestamp rep = rs.getTimestamp("replied_at");
            return new EnrollmentMeta(
                    rs.getLong("id"),
                    rs.getString("candidate_name"),
                    rs.getString("candidate_email"),
                    rs.getString("company_name"),
                    rs.getString("job_title"),
                    rs.getString("sequence_name"),
                    rs.getString("recruiter_email"),
                    rs.getString("reply_message"),
                    rep != null ? rep.toInstant() : null
            );
        }, token.trim());

        if (rows.isEmpty()) {
            throw new AppException(HttpStatus.NOT_FOUND, "This outreach reply link is invalid or expired.");
        }
        return rows.getFirst();
    }
}
