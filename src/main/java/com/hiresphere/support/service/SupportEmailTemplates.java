package com.hiresphere.support.service;

import com.hiresphere.support.dto.SupportTicketDto;

public final class SupportEmailTemplates {

    private SupportEmailTemplates() {}

    public static String receivedHtml(SupportTicketDto t, String portalUrl) {
        String rows = row("Ticket ID", "<strong>" + esc(t.ticketCode()) + "</strong>")
                + row("Category", esc(humanize(t.category())))
                + row("Priority", badge(t.priority(), priorityBg(t.priority()), priorityFg(t.priority())))
                + row("Subject", esc(t.subject()))
                + row("Status", badge("OPEN", "#fef2f2", "#b91c1c"));

        String body = "<p style='margin:0 0 12px;font-size:14px;color:#334155;line-height:1.6;'>"
                + "Hi <strong>" + esc(t.userName()) + "</strong>,</p>"
                + "<p style='margin:0 0 18px;font-size:14px;color:#334155;line-height:1.6;'>"
                + "We received your support request. Our Trust &amp; Support team is reviewing it and will reply shortly.</p>"
                + "<table style='width:100%;border-collapse:collapse;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;overflow:hidden;margin-bottom:20px;'>"
                + rows + "</table>"
                + ctaButton(portalUrl, "Track Ticket in Support Center");

        return shell("Support Desk", "Ticket Received", "#4f46e5", body);
    }

    public static String replyHtml(SupportTicketDto t, String portalUrl) {
        boolean done = "RESOLVED".equals(t.status()) || "CLOSED".equals(t.status());
        String statusBg = done ? "#ecfdf5" : "#fffbeb";
        String statusFg = done ? "#047857" : "#b45309";
        String replyText = esc(t.adminReply()).replace(String.valueOf((char) 10), "<br/>");

        String rows = row("Ticket ID", "<strong>" + esc(t.ticketCode()) + "</strong>")
                + row("Subject", esc(t.subject()))
                + row("Status", badge(humanize(t.status()), statusBg, statusFg));

        String body = "<p style='margin:0 0 12px;font-size:14px;color:#334155;line-height:1.6;'>"
                + "Hi <strong>" + esc(t.userName()) + "</strong>,</p>"
                + "<p style='margin:0 0 18px;font-size:14px;color:#334155;line-height:1.6;'>"
                + "Our support team has posted an update on your request.</p>"
                + "<table style='width:100%;border-collapse:collapse;background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;overflow:hidden;margin-bottom:18px;'>"
                + rows + "</table>"
                + "<div style='border-left:4px solid #10b981;background:#ecfdf5;padding:14px 16px;border-radius:0 10px 10px 0;margin-bottom:22px;'>"
                + "<div style='font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:0.06em;color:#047857;margin-bottom:6px;'>Support Team Response</div>"
                + "<div style='font-size:14px;color:#064e3b;line-height:1.6;'>" + replyText + "</div>"
                + "</div>"
                + ctaButton(portalUrl, "View Ticket &amp; History");

        return shell("Support Desk", "Ticket " + humanize(t.status()), "#059669", body);
    }

    private static String shell(String kicker, String heading, String accent, String body) {
        return "<!DOCTYPE html><html><body style='margin:0;padding:24px 12px;background:#f1f5f9;font-family:-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,Arial,sans-serif;'>"
                + "<div style='max-width:560px;margin:0 auto;background:#ffffff;border:1px solid #e2e8f0;border-radius:16px;overflow:hidden;box-shadow:0 1px 3px rgba(15,23,42,0.06);'>"
                + "<div style='background:#0f172a;padding:20px 24px;'>"
                + "<div style='font-size:15px;font-weight:800;color:#ffffff;letter-spacing:-0.01em;'>Hire<span style='color:#818cf8;'>Sphere</span></div>"
                + "<div style='margin-top:8px;display:inline-block;background:" + accent + ";color:#ffffff;font-size:11px;font-weight:700;padding:3px 10px;border-radius:999px;text-transform:uppercase;letter-spacing:0.05em;'>" + esc(kicker) + "</div>"
                + "<h1 style='margin:10px 0 0;font-size:20px;font-weight:800;color:#ffffff;'>" + esc(heading) + "</h1>"
                + "</div>"
                + "<div style='padding:24px;'>" + body + "</div>"
                + "<div style='background:#f8fafc;border-top:1px solid #e2e8f0;padding:14px 24px;font-size:11px;color:#64748b;text-align:center;'>"
                + "Sent by HireSphere Trust &amp; Support · Automated notification."
                + "</div></div></body></html>";
    }

    private static String row(String label, String valueHtml) {
        return "<tr>"
                + "<td style='padding:10px 14px;border-bottom:1px solid #e2e8f0;font-size:12px;font-weight:700;color:#64748b;width:110px;'>" + esc(label) + "</td>"
                + "<td style='padding:10px 14px;border-bottom:1px solid #e2e8f0;font-size:13px;color:#0f172a;'>" + valueHtml + "</td>"
                + "</tr>";
    }

    private static String badge(String text, String bg, String fg) {
        return "<span style='display:inline-block;background:" + bg + ";color:" + fg + ";font-size:11px;font-weight:700;padding:2px 8px;border-radius:999px;'>" + esc(text) + "</span>";
    }

    private static String ctaButton(String url, String label) {
        return "<div style='text-align:left;'>"
                + "<a href='" + url + "' style='display:inline-block;background:#4f46e5;color:#ffffff;text-decoration:none;font-size:13px;font-weight:700;padding:10px 18px;border-radius:10px;'>" + label + " &rarr;</a>"
                + "</div>";
    }

    private static String priorityBg(String p) {
        if ("URGENT".equals(p)) return "#fee2e2";
        if ("HIGH".equals(p)) return "#fef3c7";
        return "#e0f2fe";
    }

    private static String priorityFg(String p) {
        if ("URGENT".equals(p)) return "#b91c1c";
        if ("HIGH".equals(p)) return "#b45309";
        return "#0369a1";
    }

    private static String humanize(String s) {
        if (s == null || s.isBlank()) return "";
        String[] parts = s.toLowerCase().split("_");
        StringBuilder sb = new StringBuilder();
        for (String pt : parts) {
            if (pt.isEmpty()) continue;
            if (sb.length() > 0) sb.append(" ");
            sb.append(Character.toUpperCase(pt.charAt(0))).append(pt.substring(1));
        }
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
