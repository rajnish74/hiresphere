package com.hiresphere.notification.service;

import com.hiresphere.config.EmailProperties;
import com.hiresphere.notification.entity.EmailLog;
import com.hiresphere.notification.entity.EmailStatus;
import com.hiresphere.notification.repository.EmailLogRepository;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final EmailProperties props;
    private final EmailLogRepository logRepository;

    @Value("${BREVO_API_KEY:}")
    private String brevoApiKey;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public void send(String to, String subject, String template, Map<String, Object> model) {
        if (!props.enabled()) {
            log.info("Email disabled, skipping template '{}'", template);
            return;
        }
        String cleanSubject = subject.replaceAll("[\\r\\n]+", " ").trim();

        String html;
        try {
            html = render(template, model);
        } catch (Exception e) {
            log.error("Could not render email template '{}'", template, e);
            record(to, cleanSubject, template, EmailStatus.FAILED, 0, e);
            return;
        }

        Exception last = null;
        int attempts = 0;
        while (attempts < props.maxAttempts()) {
            attempts++;
            try {
                deliver(to, cleanSubject, html);
                record(to, cleanSubject, template, EmailStatus.SENT, attempts, null);
                return;
            } catch (Exception e) {
                last = e;
                log.warn("Email '{}' failed (attempt {}/{}): {}", template, attempts,
                        props.maxAttempts(), e.getMessage());
                if (attempts < props.maxAttempts() && !pause(props.retryDelayMs() * attempts)) {
                    break;
                }
            }
        }
        record(to, cleanSubject, template, EmailStatus.FAILED, attempts, last);
    }

    public void sendRawHtml(String to, String subject, String html, String templateTag) throws Exception {
        if (!props.enabled()) {
            log.info("Email disabled, skipping '{}'", templateTag);
            return;
        }
        String cleanSubject = subject.replaceAll("[\\r\\n]+", " ").trim();
        try {
            deliver(to, cleanSubject, html);
            record(to, cleanSubject, templateTag, EmailStatus.SENT, 1, null);
        } catch (Exception e) {
            record(to, cleanSubject, templateTag, EmailStatus.FAILED, 1, e);
            throw e;
        }
    }

    private void deliver(String to, String subject, String html) throws Exception {
        if (brevoApiKey != null && !brevoApiKey.isBlank()) {
            deliverViaBrevo(to, subject, html);
        } else {
            deliverViaSmtp(to, subject, html);
        }
    }

    private String render(String template, Map<String, Object> model) {
        Context context = new Context(Locale.ENGLISH);
        context.setVariables(model);
        return templateEngine.process("email/" + template, context);
    }

    private void deliverViaSmtp(String to, String subject, String html) throws Exception {
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
        helper.setFrom(props.from());
        helper.setTo(to);
        helper.setSubject(subject);
        helper.setText(html, true);
        mailSender.send(message);
    }

    private void deliverViaBrevo(String to, String subject, String html) throws Exception {
        Map<String, Object> body = Map.of(
                "sender", brevoSender(props.from()),
                "to", List.of(Map.of("email", to)),
                "subject", subject,
                "htmlContent", html
        );
        String json = JsonMapper.builder().build().writeValueAsString(body);
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                .timeout(Duration.ofSeconds(15))
                .header("accept", "application/json")
                .header("content-type", "application/json")
                .header("api-key", brevoApiKey.trim())
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            throw new IllegalStateException("Brevo HTTP " + resp.statusCode() + ": " + resp.body());
        }
    }

    static Map<String, String> brevoSender(String from) {
        String value = from == null ? "" : from.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("^\\s*\"?([^\"<]*?)\"?\\s*<([^>]+)>\\s*$").matcher(value);
        if (m.matches()) {
            String name = m.group(1).trim();
            return Map.of("name", name.isEmpty() ? "HireSphere" : name, "email", m.group(2).trim());
        }
        return Map.of("name", "HireSphere", "email", value);
    }

    private boolean pause(long millis) {
        if (millis <= 0) return true;
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void record(String to, String subject, String template, EmailStatus status,
                        int attempts, Exception error) {
        try {
            logRepository.save(EmailLog.of(to, subject, template, status, attempts,
                    error == null ? null : error.getClass().getSimpleName() + ": " + error.getMessage()));
        } catch (Exception e) {
            log.error("Could not write email log", e);
        }
    }

    public void logSkipped(String to, String subject, String template) {
        record(to, subject.replaceAll("[\\r\\n]+", " ").trim(), template, EmailStatus.SKIPPED, 0, null);
    }
}
