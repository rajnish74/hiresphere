package com.hiresphere.offer.service;

import com.hiresphere.config.EmailProperties;
import com.hiresphere.offer.entity.JobOffer;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class OfferEmailService {

    private final JavaMailSender mailSender;
    private final EmailProperties emailProps;

    public void sendOfferToCandidate(String toEmail, JobOffer offer, byte[] pdfBytes) {
        if (!emailProps.enabled() || toEmail == null || toEmail.isBlank()) return;

        String subject = "Official Job Offer: " + offer.getJobTitle() + " at " + offer.getCompanyName();
        String portalLink = emailProps.frontendUrl() + "/applications?open=" + offer.getApplicationId();
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f172a;">
                  <h2 style="color:#4f46e5;">Congratulations, %s!</h2>
                  <p><strong>%s</strong> has extended you an official job offer for the role of <strong>%s</strong>.</p>
                  <table style="width:100%%;border-collapse:collapse;margin:16px 0;font-size:14px;">
                    <tr><td style="padding:6px 0;color:#64748b;">Compensation</td><td style="padding:6px 0;font-weight:bold;">%s</td></tr>
                    <tr><td style="padding:6px 0;color:#64748b;">Joining Date</td><td style="padding:6px 0;font-weight:bold;">%s</td></tr>
                    <tr><td style="padding:6px 0;color:#64748b;">Work Location</td><td style="padding:6px 0;font-weight:bold;">%s</td></tr>
                    <tr><td style="padding:6px 0;color:#64748b;">Valid Until</td><td style="padding:6px 0;font-weight:bold;">%s</td></tr>
                  </table>
                  <p>Your formal Offer Letter PDF is attached to this email. You can also review and digitally sign it directly on HireSphere:</p>
                  <p><a href="%s" style="display:inline-block;background:#4f46e5;color:#ffffff;padding:10px 18px;border-radius:8px;text-decoration:none;font-weight:bold;">Review &amp; Sign Offer</a></p>
                </div>
                """.formatted(
                esc(offer.getCandidateName()), esc(offer.getCompanyName()), esc(offer.getJobTitle()),
                esc(offer.getOfferedCtc()), offer.getJoiningDate(), esc(offer.getWorkLocation()),
                offer.getExpiresAt(), portalLink
        );

        deliverWithPdf(toEmail, subject, html, "Offer-Letter-" + offer.getApplicationId() + ".pdf", pdfBytes);
    }

    public void sendOfferAcceptedToRecruiter(String toEmail, JobOffer offer, byte[] signedPdfBytes) {
        if (!emailProps.enabled() || toEmail == null || toEmail.isBlank()) return;

        String subject = "Offer Accepted: " + offer.getCandidateName() + " (" + offer.getJobTitle() + ")";
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f172a;">
                  <h2 style="color:#059669;">Offer Digitally Signed &amp; Accepted!</h2>
                  <p><strong>%s</strong> has accepted and digitally signed your offer for <strong>%s</strong>.</p>
                  <p><strong>Signed as:</strong> %s<br/><strong>CTC:</strong> %s<br/><strong>Joining Date:</strong> %s</p>
                  <p>The signed Offer Letter PDF is attached for your records, and the candidate has been automatically moved to <strong>HIRED</strong>.</p>
                </div>
                """.formatted(
                esc(offer.getCandidateName()), esc(offer.getJobTitle()),
                esc(offer.getSignedName()), esc(offer.getOfferedCtc()), offer.getJoiningDate()
        );

        deliverWithPdf(toEmail, subject, html, "Signed-Offer-Letter-" + offer.getApplicationId() + ".pdf", signedPdfBytes);
    }

    private void deliverWithPdf(String to, String subject, String html, String filename, byte[] pdfBytes) {
        try {
            MimeMessage mime = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
            helper.setFrom(emailProps.from());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            helper.addAttachment(filename, new ByteArrayResource(pdfBytes), "application/pdf");
            mailSender.send(mime);
        } catch (Exception e) {
            log.warn("Could not send offer email with PDF to {}: {}", to, e.getMessage());
        }
    }

    public void sendSignedCopyToCandidate(String toEmail, JobOffer offer, byte[] signedPdfBytes) {
        if (!emailProps.enabled() || toEmail == null || toEmail.isBlank()) return;

        String subject = "Welcome to " + offer.getCompanyName() + " — Your Signed Offer Letter";
        String html = """
            <div style="font-family:Arial,sans-serif;max-width:560px;margin:auto;color:#0f172a;">
              <h2 style="color:#059669;">Welcome aboard, %s!</h2>
              <p>Thank you for accepting the offer for <strong>%s</strong> at <strong>%s</strong>.</p>
              <p><strong>Signed as:</strong> %s<br/><strong>Compensation:</strong> %s<br/><strong>Joining Date:</strong> %s<br/><strong>Location:</strong> %s</p>
              <p>Your final digitally signed Official Offer Letter PDF is attached to this email for your permanent records.</p>
            </div>
            """.formatted(
                esc(offer.getCandidateName()), esc(offer.getJobTitle()), esc(offer.getCompanyName()),
                esc(offer.getSignedName()), esc(offer.getOfferedCtc()), offer.getJoiningDate(), esc(offer.getWorkLocation())
        );

        deliverWithPdf(toEmail, subject, html, "Signed-Offer-Letter-" + offer.getApplicationId() + ".pdf", signedPdfBytes);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}