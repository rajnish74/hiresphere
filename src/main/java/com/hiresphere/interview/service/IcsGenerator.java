package com.hiresphere.interview.service;

import com.hiresphere.interview.entity.Interview;
import com.hiresphere.interview.entity.InterviewSlot;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class IcsGenerator {

    private static final DateTimeFormatter ICS_UTC =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private IcsGenerator() {
    }

    public static byte[] build(Interview interview, InterviewSlot slot) {
        String uid = "interview-" + interview.getId() + "@hiresphere.app";
        String now = ICS_UTC.format(Instant.now());
        String summary = interview.getRoundTitle() + " - " + interview.getJobTitle();

        StringBuilder desc = new StringBuilder();
        desc.append("HireSphere Interview\\n");
        desc.append("Role: ").append(escape(interview.getJobTitle())).append("\\n");
        desc.append("Candidate: ").append(escape(interview.getCandidateName()));
        if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
            desc.append("\\nMeeting link: ").append(escape(interview.getMeetingLink()));
        }
        if (interview.getNotes() != null && !interview.getNotes().isBlank()) {
            desc.append("\\nNotes: ").append(escape(interview.getNotes()));
        }

        StringBuilder ics = new StringBuilder();
        ics.append("BEGIN:VCALENDAR\r\n");
        ics.append("VERSION:2.0\r\n");
        ics.append("PRODID:-//HireSphere//Interview Scheduler//EN\r\n");
        ics.append("CALSCALE:GREGORIAN\r\n");
        ics.append("METHOD:PUBLISH\r\n");
        ics.append("BEGIN:VEVENT\r\n");
        ics.append("UID:").append(uid).append("\r\n");
        ics.append("DTSTAMP:").append(now).append("\r\n");
        ics.append("DTSTART:").append(ICS_UTC.format(slot.getStartsAt())).append("\r\n");
        ics.append("DTEND:").append(ICS_UTC.format(slot.getEndsAt())).append("\r\n");
        ics.append("SUMMARY:").append(escape(summary)).append("\r\n");
        ics.append("DESCRIPTION:").append(desc).append("\r\n");
        if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
            ics.append("LOCATION:").append(escape(interview.getMeetingLink())).append("\r\n");
            ics.append("URL:").append(interview.getMeetingLink().trim()).append("\r\n");
        }
        ics.append("STATUS:CONFIRMED\r\n");
        ics.append("END:VEVENT\r\n");
        ics.append("END:VCALENDAR\r\n");

        return ics.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String escape(String value) {
        if (value == null) return "";
        return value
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n");
    }
}