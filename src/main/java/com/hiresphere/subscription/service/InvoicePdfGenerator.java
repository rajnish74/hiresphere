package com.hiresphere.subscription.service;

import com.hiresphere.subscription.entity.BillingPayment;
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
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Component
public class InvoicePdfGenerator {

    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a z")
            .withZone(ZoneId.of("Asia/Kolkata"));

    public String invoiceNumber(BillingPayment payment) {
        return String.format("HS-INV-%06d", payment.getId() == null ? 0L : payment.getId());
    }

    public byte[] generate(BillingPayment payment, String companyName, String billedToEmail) {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font oblique = new PDType1Font(Standard14Fonts.FontName.HELVETICA_OBLIQUE);

            float margin = 48f;
            float pageWidth = page.getMediaBox().getWidth();
            float pageHeight = page.getMediaBox().getHeight();
            float contentWidth = pageWidth - (margin * 2);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                // Header Banner
                cs.setNonStrokingColor(new Color(79, 70, 229));
                cs.addRect(0, pageHeight - 96f, pageWidth, 96f);
                cs.fill();

                cs.setNonStrokingColor(Color.WHITE);
                drawText(cs, bold, 22, margin, pageHeight - 46f, "HIRESPHERE");
                drawText(cs, regular, 10, margin, pageHeight - 66f,
                        "SAAS SUBSCRIPTION INVOICE  |  TEST MODE RECEIPT");

                String invNo = invoiceNumber(payment);
                drawText(cs, bold, 12, pageWidth - margin - 140f, pageHeight - 46f, invNo);
                drawText(cs, regular, 9.5f, pageWidth - margin - 140f, pageHeight - 64f,
                        "Status: " + safe(payment.getStatus()));

                float y = pageHeight - 134f;
                cs.setNonStrokingColor(new Color(15, 23, 42));

                // Billed To & Metadata
                Instant issuedAt = payment.getPaidAt() != null ? payment.getPaidAt() : payment.getCreatedAt();
                drawText(cs, bold, 11, margin, y, "Billed To");
                drawText(cs, bold, 11, pageWidth - margin - 190f, y, "Invoice Details");
                y -= 18f;

                drawText(cs, bold, 10.5f, margin, y, safe(companyName));
                drawText(cs, regular, 9.5f, pageWidth - margin - 190f, y,
                        "Date: " + (issuedAt != null ? TS_FMT.format(issuedAt) : "-"));
                y -= 15f;

                drawText(cs, regular, 9.5f, margin, y, safe(billedToEmail));
                drawText(cs, regular, 9.5f, pageWidth - margin - 190f, y,
                        "Order ID: " + safe(payment.getRazorpayOrderId()));
                y -= 15f;

                drawText(cs, regular, 9.5f, margin, y, "Company ID: #" + payment.getCompanyId());
                drawText(cs, regular, 9.5f, pageWidth - margin - 190f, y,
                        "Payment ID: " + safe(payment.getRazorpayPaymentId()));

                y -= 36f;

                // Line-Item Table Header
                cs.setNonStrokingColor(new Color(241, 245, 249));
                cs.addRect(margin, y - 24f, contentWidth, 26f);
                cs.fill();

                cs.setNonStrokingColor(new Color(15, 23, 42));
                drawText(cs, bold, 10, margin + 12f, y - 15f, "Description");
                drawText(cs, bold, 10, margin + 270f, y - 15f, "Billing Cycle");
                drawText(cs, bold, 10, pageWidth - margin - 100f, y - 15f, "Amount");

                y -= 24f;

                // Line-Item Row
                long totalInr = payment.getAmountPaise() / 100L;
                long baseInr = Math.round(totalInr / 1.18);
                long gstInr = totalInr - baseInr;

                cs.setStrokingColor(new Color(226, 232, 240));
                cs.addRect(margin, y - 34f, contentWidth, 34f);
                cs.stroke();

                drawText(cs, regular, 10, margin + 12f, y - 21f,
                        "HireSphere " + safe(payment.getPlanCode()) + " Subscription Plan");
                drawText(cs, regular, 10, margin + 270f, y - 21f, safe(payment.getBillingCycle()));
                drawText(cs, bold, 10, pageWidth - margin - 100f, y - 21f, formatInr(totalInr));

                y -= 58f;

                // Totals Box (Inclusive 18% GST breakdown)
                float boxX = pageWidth - margin - 220f;
                float boxW = 220f;
                cs.setNonStrokingColor(new Color(248, 250, 252));
                cs.addRect(boxX, y - 78f, boxW, 82f);
                cs.fill();
                cs.setStrokingColor(new Color(226, 232, 240));
                cs.addRect(boxX, y - 78f, boxW, 82f);
                cs.stroke();

                cs.setNonStrokingColor(new Color(51, 65, 85));
                drawText(cs, regular, 9.5f, boxX + 12f, y - 16f, "Taxable Subtotal:");
                drawText(cs, regular, 9.5f, boxX + 120f, y - 16f, formatInr(baseInr));

                drawText(cs, regular, 9.5f, boxX + 12f, y - 34f, "GST (18% incl.):");
                drawText(cs, regular, 9.5f, boxX + 120f, y - 34f, formatInr(gstInr));

                cs.setNonStrokingColor(new Color(15, 23, 42));
                drawText(cs, bold, 11, boxX + 12f, y - 60f, "Total Paid:");
                drawText(cs, bold, 11, boxX + 120f, y - 60f, formatInr(totalInr));

                // Footer
                cs.setNonStrokingColor(new Color(100, 116, 139));
                drawText(cs, oblique, 9, margin, 72f,
                        "This is a computer-generated test-mode invoice from HireSphere. No real money was charged.");
                drawText(cs, regular, 8.5f, margin, 56f,
                        "Support: billing@hiresphere.local  |  Currency: " + safe(payment.getCurrency()));
            }

            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to generate invoice PDF", e);
        }
    }

    private static String formatInr(long amountInr) {
        return "INR " + NumberFormat.getNumberInstance(Locale.US).format(amountInr);
    }

    private static void drawText(PDPageContentStream cs, PDType1Font font, float size,
                                 float x, float y, String text) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(text);
        cs.endText();
    }

    private static String safe(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        return value.replaceAll("[^\\x20-\\x7E]", " ").trim();
    }
}
