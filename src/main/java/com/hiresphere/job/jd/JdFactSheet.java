package com.hiresphere.job.jd;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class JdFactSheet {

    private static final String NOT_SPECIFIED = "not specified";

    private JdFactSheet() {
    }

    public static String build(JdBrief brief) {
        List<String> lines = new ArrayList<>();
        lines.add("job_title: " + brief.title());
        lines.add("level: " + (brief.level() == null ? NOT_SPECIFIED : brief.level().label()));
        lines.add("min_experience_years: " + (brief.minExperienceYears() == null ? NOT_SPECIFIED
                : String.valueOf(brief.minExperienceYears())));
        lines.add("work_mode: " + (brief.workMode() == null ? NOT_SPECIFIED : brief.workMode().name()));
        lines.add("location: " + (brief.location() == null ? NOT_SPECIFIED : brief.location()));
        lines.add("skills: " + (brief.skills().isEmpty() ? "none"
                : brief.skills().stream().map(s -> s.replace(';', ',')).collect(Collectors.joining("; "))));
        if (brief.highlights().isEmpty()) {
            lines.add("highlight: none");
        } else {
            brief.highlights().forEach(h -> lines.add("highlight: " + h));
        }
        return String.join("\n", lines);
    }
}