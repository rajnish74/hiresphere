package com.hiresphere.offer.service;

import com.hiresphere.offer.entity.JobOffer;
import com.hiresphere.offer.entity.OfferStatus;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Component
public class OfferLetterPdfGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")
            .withZone(ZoneId.of("Asia/Kolkata"));

    public byte[] generate(JobOffer offer) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font oblique = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);

            float margin = 52f;
            float pageWidth = page.getMediaBox().getWidth();
            float contentWidth = pageWidth - (margin * 2);
            float y = page.getMediaBox().getHeight() - 56f;

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                // Branded Top Banner
                cs.setNonStrokingColor(new Color(79, 70, 229)); // Indigo primary
                cs.addRect(0, page.getMediaBox().getHeight() - 92f, pageWidth, 92f);
                cs.fill();

                cs.setNonStrokingColor(Color.WHITE);
                drawText(cs, bold, 20, margin, page.getMediaBox().getHeight() - 46f,
                        safe(offer.getCompanyName()));
                drawText(cs, regular, 10, margin, page.getMediaBox().getHeight() - 66f,
                        "OFFICIAL EMPLOYMENT OFFER LETTER  |  Powered by HireSphere");

                y = page.getMediaBox().getHeight() - 128f;
                cs.setNonStrokingColor(new Color(15, 23, 42));

                drawText(cs, regular, 10, margin, y,
                        "Date: " + DATE_FMT.format(offer.getUpdatedAt().atZone(ZoneId.of("Asia/Kolkata")).toLocalDate()));
                y -= 24f;

                drawText(cs, bold, 12, margin, y, "Dear " + safe(offer.getCandidateName()) + ",");
                y -= 20f;

                String intro = "We are pleased to formally offer you the position of "
                        + safe(offer.getJobTitle()) + " at " + safe(offer.getCompanyName())
                        + ". Below are the key terms of your employment offer:";
                y = drawWrappedText(cs, regular, 10.5f, margin, y, contentWidth, 15f, intro);
                y -= 14f;

                // Offer Details Box
                float boxHeight = 132f;
                cs.setNonStrokingColor(new Color(248, 250, 252));
                cs.addRect(margin, y - boxHeight, contentWidth, boxHeight);
                cs.fill();
                cs.setStrokingColor(new Color(226, 232, 240));
                cs.addRect(margin, y - boxHeight, contentWidth, boxHeight);
                cs.stroke();

                float rowY = y - 22f;
                drawKeyValue(cs, bold, regular, margin + 14f, rowY, "Role / Designation:", safe(offer.getJobTitle()));
                rowY -= 22f;
                drawKeyValue(cs, bold, regular, margin + 14f, rowY, "Compensation (CTC):", safe(offer.getOfferedCtc()));
                rowY -= 22f;
                drawKeyValue(cs, bold, regular, margin + 14f, rowY, "Employment Type:", safe(offer.getEmploymentType()));
                rowY -= 22f;
                drawKeyValue(cs, bold, regular, margin + 14f, rowY, "Work Location:", safe(offer.getWorkLocation()));
                rowY -= 22f;
                drawKeyValue(cs, bold, regular, margin + 14f, rowY, "Joining Date:",
                        DATE_FMT.format(offer.getJoiningDate()) + "   |   Offer Valid Until: " + DATE_FMT.format(offer.getExpiresAt()));

                y -= (boxHeight + 24f);

                // Additional Terms
                if (offer.getTermsNotes() != null && !offer.getTermsNotes().isBlank()) {
                    cs.setNonStrokingColor(new Color(15, 23, 42));
                    drawText(cs, bold, 11, margin, y, "Additional Terms & Benefits");
                    y -= 16f;
                    cs.setNonStrokingColor(new Color(51, 65, 85));
                    y = drawWrappedText(cs, regular, 10f, margin, y, contentWidth, 14.5f, safe(offer.getTermsNotes()));
                    y -= 16f;
                }

                // Closing & Signature Section
                cs.setNonStrokingColor(new Color(15, 23, 42));
                y = drawWrappedText(cs, regular, 10f, margin, y, contentWidth, 14.5f,
                        "Please review and confirm your acceptance via your HireSphere Candidate Portal on or before "
                                + DATE_FMT.format(offer.getExpiresAt()) + ".");
                y -= 28f;

                drawText(cs, bold, 10.5f, margin, y, "Issued by: " + safe(offer.getCompanyName()) + " Hiring Team");
                y -= 30f;

                if (offer.getStatus() == OfferStatus.ACCEPTED && offer.getSignedName() != null) {
                    cs.setNonStrokingColor(new Color(236, 253, 245));
                    cs.addRect(margin, y - 54f, contentWidth, 62f);
                    cs.fill();
                    cs.setStrokingColor(new Color(16, 185, 129));
                    cs.addRect(margin, y - 54f, contentWidth, 62f);
                    cs.stroke();

                    cs.setNonStrokingColor(new Color(6, 95, 70));
                    drawText(cs, bold, 11, margin + 14f, y - 14f, "DIGITALLY ACCEPTED & SIGNED");
                    drawText(cs, oblique, 11, margin + 14f, y - 32f,
                            "Signed by: " + safe(offer.getSignedName()));
                    String ts = offer.getRespondedAt() != null ? TS_FMT.format(offer.getRespondedAt()) : "";
                    drawText(cs, regular, 9.5f, margin + 14f, y - 47f,
                            "Verified on HireSphere (" + ts + " IST)");
                } else {
                    cs.setNonStrokingColor(new Color(100, 116, 139));
                    drawText(cs, oblique, 10, margin, y,
                            "Offer Status: " + offer.getStatus().name() + " (Pending Candidate E-Signature)");
                }
            }

            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate Offer Letter PDF", e);
        }
    }

    private void drawKeyValue(PDPageContentStream cs, PDType1Font bold, PDType1Font regular,
                              float x, float y, String label, String value) throws IOException {
        cs.setNonStrokingColor(new Color(71, 85, 105));
        drawText(cs, bold, 10, x, y, label);
        cs.setNonStrokingColor(new Color(15, 23, 42));
        drawText(cs, regular, 10, x + 135f, y, value);
    }

    private void drawText(PDPageContentStream cs, PDType1Font font, float size,
                          float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(text);
        cs.endText();
    }

    private float drawWrappedText(PDPageContentStream cs, PDType1Font font, float size,
                                  float x, float startY, float maxWidth, float leading, String text) throws IOException {
        List<String> lines = wrap(font, size, text, maxWidth);
        float y = startY;
        for (String line : lines) {
            drawText(cs, font, size, x, y, line);
            y -= leading;
        }
        return y;
    }

    private List<String> wrap(PDType1Font font, float size, String text, float maxWidth) throws IOException {
        List<String> result = new ArrayList<>();
        for (String paragraph : text.split("\\R")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split("\\s+")) {
                if (word.isEmpty()) continue;
                String candidate = line.isEmpty() ? word : line + " " + word;
                if (font.getStringWidth(candidate) / 1000f * size <= maxWidth) {
                    line = new StringBuilder(candidate);
                } else {
                    if (!line.isEmpty()) result.add(line.toString());
                    line = new StringBuilder(word);
                }
            }
            if (!line.isEmpty()) result.add(line.toString());
        }
        return result;
    }

    private String safe(String s) {
        if (s == null) return "";
        return s.replace("₹", "INR ")
                .replace("–", "-")
                .replace("—", "-")
                .replaceAll("[^\\x20-\\x7E\\n\\r]", "");
    }
}