package com.hiresphere.job.jd;

import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.job.entity.WorkMode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;


public record JdBrief(String title, JdLevel level, List<String> skills, Integer minExperienceYears,
                      WorkMode workMode, String location, List<String> highlights) {

    public static final int MAX_SKILLS = 15;
    public static final int MAX_HIGHLIGHTS = 8;

    public JdBrief {
        title = oneLine(title, 100);
        skills = distinct(skills, 60, MAX_SKILLS);
        highlights = distinct(highlights, 200, MAX_HIGHLIGHTS);
        String cleanLocation = oneLine(location, 100);
        location = cleanLocation.isEmpty() ? null : cleanLocation;
        minExperienceYears = minExperienceYears == null ? null : Math.max(0, Math.min(40, minExperienceYears));
    }

    static String oneLine(String value, int max) {
        if (value == null) {
            return "";
        }
        return UntrustedText.clean(value, max).text()
                .replaceAll("\\s+", " ")
                .replaceAll("<{3,}", "<<")
                .replaceAll(">{3,}", ">>")
                .strip();
    }

    private static List<String> distinct(List<String> values, int maxLength, int maxItems) {
        if (values == null) {
            return List.of();
        }
        Set<String> seen = new HashSet<>();
        List<String> out = new ArrayList<>();
        for (String value : values) {
            String clean = oneLine(value, maxLength);
            if (clean.isEmpty() || !seen.add(clean.toLowerCase(Locale.ROOT))) {
                continue;
            }
            out.add(clean);
            if (out.size() == maxItems) {
                break;
            }
        }
        return List.copyOf(out);
    }
}