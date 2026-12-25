package com.hiresphere.config;

import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class BrevoMailSenderPostProcessor implements BeanPostProcessor {

    @Value("${BREVO_API_KEY:}")
    private String brevoApiKey;

    @Value("${app.email.from:HireSphere <noreply@hiresphere.local>}")
    private String defaultFrom;

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof JavaMailSender delegate && !(bean instanceof BrevoJavaMailSenderProxy)) {
            if (brevoApiKey != null && !brevoApiKey.isBlank()) {
                log.info("Wrapping JavaMailSender bean '{}' with Brevo HTTPS transport (port 443)", beanName);
                return new BrevoJavaMailSenderProxy(delegate, brevoApiKey.trim(), defaultFrom);
            }
        }
        return bean;
    }

    private record EmailRecipient(String email) {}
    private record AttachmentPayload(String name, String content) {}

    private static final class BrevoJavaMailSenderProxy implements JavaMailSender {

        private final JavaMailSender delegate;
        private final String apiKey;
        private final String defaultFrom;
        private final HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        private final JsonMapper jsonMapper = JsonMapper.builder().build();

        BrevoJavaMailSenderProxy(JavaMailSender delegate, String apiKey, String defaultFrom) {
            this.delegate = delegate;
            this.apiKey = apiKey;
            this.defaultFrom = defaultFrom;
        }

        @Override
        public MimeMessage createMimeMessage() {
            return delegate.createMimeMessage();
        }

        @Override
        public MimeMessage createMimeMessage(InputStream contentStream) throws MailException {
            return delegate.createMimeMessage(contentStream);
        }

        @Override
        public void send(MimeMessage mimeMessage) throws MailException {
            try {
                deliverViaBrevo(mimeMessage);
            } catch (Exception e) {
                throw new MailSendException("Brevo HTTPS delivery failed: " + e.getMessage(), e);
            }
        }

        @Override
        public void send(MimeMessage... mimeMessages) throws MailException {
            for (MimeMessage m : mimeMessages) {
                send(m);
            }
        }

        @Override
        public void send(SimpleMailMessage simpleMessage) throws MailException {
            delegate.send(simpleMessage);
        }

        @Override
        public void send(SimpleMailMessage... simpleMessages) throws MailException {
            delegate.send(simpleMessages);
        }

        private void deliverViaBrevo(MimeMessage mime) throws Exception {
            Address[] toAddrs = mime.getRecipients(Message.RecipientType.TO);
            if (toAddrs == null || toAddrs.length == 0) {
                throw new IllegalArgumentException("Email has no TO recipients");
            }
            List<EmailRecipient> toList = new ArrayList<>();
            for (Address addr : toAddrs) {
                String email = (addr instanceof InternetAddress ia) ? ia.getAddress() : addr.toString();
                toList.add(new EmailRecipient(email.trim()));
            }

            String subject = mime.getSubject() == null ? "HireSphere Notification" : mime.getSubject().trim();
            ExtractedContent extracted = extractContent(mime);
            String html = extracted.html != null && !extracted.html.isBlank()
                    ? wrapIfPlain(extracted.html, subject)
                    : wrapIfPlain("<p>" + (extracted.text == null ? "" : extracted.text.replace("\n", "<br/>")) + "</p>", subject);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("sender", parseSender(defaultFrom));
            body.put("to", toList);
            body.put("subject", subject);
            body.put("htmlContent", html);

            Address[] replyTo = mime.getReplyTo();
            if (replyTo != null && replyTo.length > 0) {
                Address first = replyTo[0];
                String replyEmail = (first instanceof InternetAddress ia) ? ia.getAddress() : first.toString();
                body.put("replyTo", new EmailRecipient(replyEmail.trim()));
            }
            if (!extracted.attachments.isEmpty()) {
                body.put("attachment", extracted.attachments);
            }

            String json = jsonMapper.writeValueAsString(body);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                    .timeout(Duration.ofSeconds(15))
                    .header("accept", "application/json")
                    .header("content-type", "application/json")
                    .header("api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw new IllegalStateException("Brevo HTTP " + resp.statusCode() + ": " + resp.body());
            }
        }

        private static String wrapIfPlain(String html, String subject) {
            if (html.contains("role=\"presentation\"") || html.contains("background-color:#f1f5f9")) {
                return html;
            }
            return """
                    <div style="margin:0;padding:24px 12px;background-color:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Arial,sans-serif;color:#0f172a;">
                      <div style="max-width:560px;margin:0 auto;background-color:#ffffff;border:1px solid #e2e8f0;border-radius:14px;overflow:hidden;">
                        <div style="background-color:#4f46e5;padding:18px 24px;color:#ffffff;">
                          <div style="font-size:11px;font-weight:700;letter-spacing:0.08em;text-transform:uppercase;opacity:0.9;">HireSphere</div>
                          <div style="margin-top:4px;font-size:17px;font-weight:700;">%s</div>
                        </div>
                        <div style="padding:24px;font-size:14px;line-height:1.65;color:#334155;">%s</div>
                        <div style="padding:12px 24px;background-color:#f8fafc;border-top:1px solid #e2e8f0;font-size:12px;color:#94a3b8;">
                          HireSphere &middot; Verified Tech Hiring Platform
                        </div>
                      </div>
                    </div>
                    """.formatted(subject.replace("<", "&lt;").replace(">", "&gt;"), html);
        }

        private static final class ExtractedContent {
            String html;
            String text;
            final List<AttachmentPayload> attachments = new ArrayList<>();
        }

        private static ExtractedContent extractContent(Part part) throws Exception {
            ExtractedContent out = new ExtractedContent();
            collectPart(part, out);
            return out;
        }

        private static void collectPart(Part part, ExtractedContent out) throws Exception {
            String disposition = part.getDisposition();
            if (Part.ATTACHMENT.equalsIgnoreCase(disposition) || part.getFileName() != null) {
                try (InputStream is = part.getInputStream()) {
                    byte[] bytes = is.readAllBytes();
                    String name = part.getFileName() != null ? part.getFileName() : "attachment.pdf";
                    out.attachments.add(new AttachmentPayload(
                            name,
                            Base64.getEncoder().encodeToString(bytes)
                    ));
                }
                return;
            }
            if (part.isMimeType("text/html")) {
                out.html = String.valueOf(part.getContent());
            } else if (part.isMimeType("text/plain") && out.text == null) {
                out.text = String.valueOf(part.getContent());
            } else if (part.isMimeType("multipart/*")) {
                Multipart mp = (Multipart) part.getContent();
                for (int i = 0; i < mp.getCount(); i++) {
                    BodyPart bp = mp.getBodyPart(i);
                    collectPart(bp, out);
                }
            }
        }

        private static Map<String, String> parseSender(String from) {
            String value = from == null ? "" : from.trim();
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("^\\s*\"?([^\"<]*?)\"?\\s*<([^>]+)>\\s*$").matcher(value);
            if (m.matches()) {
                String name = m.group(1).trim();
                return Map.of("name", name.isEmpty() ? "HireSphere" : name, "email", m.group(2).trim());
            }
            return Map.of("name", "HireSphere", "email", value);
        }
    }
}
