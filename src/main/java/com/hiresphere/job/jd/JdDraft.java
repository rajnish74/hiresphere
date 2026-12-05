package com.hiresphere.job.jd;

import java.util.List;

public record JdDraft(String about, List<String> responsibilities, List<String> requirements, List<String> niceToHave) {

    public JdDraft {
        about = about == null ? "" : about;
        responsibilities = responsibilities == null ? List.of() : List.copyOf(responsibilities);
        requirements = requirements == null ? List.of() : List.copyOf(requirements);
        niceToHave = niceToHave == null ? List.of() : List.copyOf(niceToHave);
    }
}