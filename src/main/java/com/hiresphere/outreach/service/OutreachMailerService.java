package com.hiresphere.outreach.service;

import com.hiresphere.notification.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
@RequiredArgsConstructor
public class OutreachMailerService {

    private final EmailService emailService;

    @Value("${app.frontend.base-url:https://hiresphere-frontend-xi.vercel.app}")
    private String frontendBaseUrl;

    public String interpolate(String template, String candidateName, String companyName, String jobTitle) {
        if (template == null) return "";
        return template
                .replace("{{candidateName}}", candidateName != null ? candidateName : "there")
                .replace("{{companyName}}", companyName != null ? companyName : "our team")
                .replace("{{jobTitle}}", jobTitle != null ? jobTitle : "this role");
    }

    public void sendOutreachEmail(String to, String subject, String plainBody, String companyName) throws Exception {
        sendOutreachEmail(to, subject, plainBody, companyName, null);
    }

    public void sendOutreachEmail(
            String to,
            String subject,
            String plainBody,
            String companyName,
            String replyToken
    ) throws Exception {
        String htmlBody = toCleanHtml(plainBody, companyName, replyToken);
        emailService.sendRawHtml(to, subject, htmlBody, "outreach-sequence");
    }

    private String toCleanHtml(String plainBody, String companyName, String replyToken) {
        String escaped = HtmlUtils.htmlEscape(plainBody == null ? "" : plainBody);
        String paragraphs = escaped.replace("\r\n", "\n").replace("\n", "<br/>");
        String replyButton = (replyToken == null || replyToken.isBlank()) ? "" : """
                <p style="margin:22px 0 8px;">
                  <a href="%s/outreach/reply/%s"
                     style="display:inline-block;background-color:#4f46e5;color:#ffffff;padding:11px 22px;text-decoration:none;border-radius:10px;font-weight:700;font-size:13px;">
                    Reply to Recruiter &rarr;
                  </a>
                </p>
                <p style="margin:0;font-size:12px;color:#64748b;">
                  Click above to send your response directly to the hiring team&rsquo;s HireSphere dashboard.
                </p>
                """.formatted(frontendBaseUrl.replaceAll("/+$", ""), replyToken);

        return """
                <div style="margin:0;padding:24px 12px;background-color:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Arial,sans-serif;color:#0f172a;">
                  <div style="max-width:560px;margin:0 auto;background-color:#ffffff;border:1px solid #e2e8f0;border-radius:14px;overflow:hidden;">
                    <div style="border-top:4px solid #4f46e5;padding:24px 28px;">
                      <div style="font-size:11px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;color:#4f46e5;margin-bottom:14px;">
                        %s &middot; Recruiting Team
                      </div>
                      <div style="font-size:14px;line-height:1.65;color:#1e293b;">%s</div>
                      %s
                    </div>
                    <div style="padding:12px 28px;background-color:#f8fafc;border-top:1px solid #e2e8f0;font-size:11px;color:#94a3b8;">
                      Sent via HireSphere Recruiting
                    </div>
                  </div>
                </div>
                """.formatted(HtmlUtils.htmlEscape(companyName), paragraphs, replyButton);
    }
}
