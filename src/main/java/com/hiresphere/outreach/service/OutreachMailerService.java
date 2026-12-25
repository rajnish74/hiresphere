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
        String baseUrl = frontendBaseUrl.replaceAll("/+$", "");

        String quickActions = (replyToken == null || replyToken.isBlank()) ? "" : """
                <div style="margin:24px 0 8px;padding-top:16px;border-top:1px solid #e2e8f0;">
                  <div style="font-size:11px;font-weight:700;letter-spacing:0.06em;text-transform:uppercase;color:#64748b;margin-bottom:10px;">
                    Quick One-Click Reply
                  </div>
                  <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                    <tr>
                      <td style="padding:0 8px 8px 0;">
                        <a href="%s/outreach/reply/%s?quick=INTERESTED"
                           style="display:inline-block;background-color:#059669;color:#ffffff;padding:9px 14px;text-decoration:none;border-radius:8px;font-weight:700;font-size:12px;">
                          &#10003; Yes, I&rsquo;m Interested
                        </a>
                      </td>
                      <td style="padding:0 8px 8px 0;">
                        <a href="%s/outreach/reply/%s?quick=DETAILS"
                           style="display:inline-block;background-color:#4f46e5;color:#ffffff;padding:9px 14px;text-decoration:none;border-radius:8px;font-weight:700;font-size:12px;">
                          Share CTC &amp; Details
                        </a>
                      </td>
                      <td style="padding:0 0 8px 0;">
                        <a href="%s/outreach/reply/%s?quick=NOT_NOW"
                           style="display:inline-block;background-color:#f1f5f9;color:#475569;border:1px solid #cbd5e1;padding:8px 13px;text-decoration:none;border-radius:8px;font-weight:700;font-size:12px;">
                          Not Looking Now
                        </a>
                      </td>
                    </tr>
                  </table>
                  <p style="margin:8px 0 0;font-size:12px;color:#64748b;">
                    Prefer a custom message?
                    <a href="%s/outreach/reply/%s" style="color:#4f46e5;font-weight:700;text-decoration:none;">
                      Write a custom reply &rarr;
                    </a>
                  </p>
                </div>
                """.formatted(
                baseUrl, replyToken,
                baseUrl, replyToken,
                baseUrl, replyToken,
                baseUrl, replyToken
        );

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
                """.formatted(HtmlUtils.htmlEscape(companyName), paragraphs, quickActions);
    }
}
