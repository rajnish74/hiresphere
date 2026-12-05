package com.hiresphere.job.jd;

import com.hiresphere.job.language.LanguageFlag;

import java.util.List;

public record JobDescriptionResponse(String description, Sections sections, String source, boolean degraded,
                                     String degradedReason, boolean cached, Language language) {

    public record Sections(String about, List<String> responsibilities, List<String> requirements,
                           List<String> niceToHave) {
    }

    public record Language(int high, int medium, int low, boolean truncated, List<LanguageFlag> flags) {
    }
}