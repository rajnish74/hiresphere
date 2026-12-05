package com.hiresphere.ai.skills;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

public final class InventedSkillCheck {

    private static final Set<String> AMBIGUOUS = Set.of("go", "swift", "rust", "spring", "excel", "word", "ruby",
            "spark", "express", "unity", "chef", "ant", "make");

    private InventedSkillCheck() {
    }

    public static Optional<String> find(String text, String allowedText, List<String> knownNames) {
        if (knownNames == null) {
            return Optional.empty();
        }
        for (String raw : knownNames) {
            String name = raw == null ? "" : raw.strip();
            if (name.length() < 2 || AMBIGUOUS.contains(name.toLowerCase(Locale.ROOT)) || !text.contains(name)) {
                continue;
            }
            if (SkillText.appearsIn(name, text, false) && !SkillText.appearsIn(name, allowedText, true)) {
                return Optional.of(name);
            }
        }
        return Optional.empty();
    }
}