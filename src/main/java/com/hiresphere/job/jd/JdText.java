package com.hiresphere.job.jd;

import java.util.List;
import java.util.stream.Collectors;

public final class JdText {

    private JdText() {
    }

    public static String assemble(JdDraft draft) {
        StringBuilder text = new StringBuilder("About the role\n").append(draft.about());
        section(text, "Responsibilities", draft.responsibilities());
        section(text, "Requirements", draft.requirements());
        section(text, "Nice to have", draft.niceToHave());
        return text.toString();
    }

    private static void section(StringBuilder text, String title, List<String> items) {
        if (items.isEmpty()) {
            return;
        }
        text.append("\n\n").append(title).append('\n')
                .append(items.stream().map(item -> "- " + item).collect(Collectors.joining("\n")));
    }
}