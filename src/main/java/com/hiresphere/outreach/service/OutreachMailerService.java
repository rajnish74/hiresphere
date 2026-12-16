package com.hiresphere.outreach.service;

import com.hiresphere.config.EmailProperties;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutreachMailerService {

    private final JavaMailSender mailSender;
    private final EmailProperties emailProperties;

    public String interpolate(String template, String candidateName, String companyName, String jobTitle) {
        if (template == null) return "";
        return template
                .replace("{{candidateName}}", candidateName != null ? candidateName : "there")
                .replace("{{companyName}}", companyName != null ? companyName : "our team")
                .replace("{{jobTitle}}", jobTitle != null ? jobTitle : "this role");
    }

    public void sendOutreachEmail(String to, String subject, String plainBody, String companyName) throws Exception {
        if (!emailProperties.enabled()) {
            log.info("Email disabled, skipping outreach email to {}", to);
            return;
        }
        String cleanSubject = subject.replaceAll("[\\r\\n]+", " ").trim();
        String htmlBody = toCleanHtml(plainBody, companyName);

        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
        helper.setFrom(emailProperties.from());
        helper.setTo(to);
        helper.setSubject(cleanSubject);
        helper.setText(htmlBody, true);
        mailSender.send(message);
    }

    private String toCleanHtml(String plainBody, String companyName) {
        String escaped = HtmlUtils.htmlEscape(plainBody == null ? "" : plainBody);
        String paragraphs = escaped.replace("\r\n", "\n").replace("\n", "<br/>");
        return """
                <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; color: #0f172a; line-height: 1.6; max-width: 600px;">
                  <div style="font-size: 14px;">%s</div>
                  <hr style="border: none; border-top: 1px solid #e2e8f0; margin: 24px 0 12px;" />
                  <p style="font-size: 11px; color: #64748b;">Sent via HireSphere Recruiting · %s</p>
                </div>
                """.formatted(paragraphs, HtmlUtils.htmlEscape(companyName));
    }
}