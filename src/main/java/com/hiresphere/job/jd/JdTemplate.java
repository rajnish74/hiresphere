package com.hiresphere.job.jd;

import com.hiresphere.job.entity.WorkMode;

import java.util.ArrayList;
import java.util.List;

public final class JdTemplate {

    private JdTemplate() {
    }

    public static JdDraft build(JdBrief brief) {
        StringBuilder about = new StringBuilder("We are hiring for the role of ");
        if (brief.level() != null) {
            about.append(brief.level().label()).append(' ');
        }
        about.append(brief.title());
        if (brief.location() != null) {
            about.append(" in ").append(brief.location());
        }
        if (brief.workMode() != null) {
            about.append(" (").append(mode(brief.workMode())).append(')');
        }
        about.append('.');
        if (!brief.skills().isEmpty()) {
            about.append(" You will work with ").append(join(brief.skills())).append('.');
        }

        List<String> requirements = new ArrayList<>();
        if (brief.minExperienceYears() != null && brief.minExperienceYears() > 0) {
            requirements.add("At least " + years(brief.minExperienceYears()) + " of experience.");
        }
        brief.skills().forEach(skill -> requirements.add("Experience with " + skill + "."));

        return new JdDraft(about.toString(), brief.highlights(), requirements, List.of());
    }

    private static String mode(WorkMode mode) {
        return switch (mode) {
            case REMOTE -> "remote";
            case HYBRID -> "hybrid";
            case ONSITE -> "on-site";
        };
    }

    private static String years(int n) {
        return n == 1 ? "1 year" : n + " years";
    }

    private static String join(List<String> names) {
        if (names.size() == 1) {
            return names.get(0);
        }
        return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
    }
}