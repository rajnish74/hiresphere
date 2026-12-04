package com.hiresphere.job.language;

import com.hiresphere.job.language.LanguageFlag.Severity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;

public final class InclusiveLanguageChecker {

    public static final int MAX_CHARS = 20_000;
    public static final int MAX_FLAGS = 50;
    private static final int MAX_CANDIDATES = 5_000;

    public record Report(List<LanguageFlag> flags, boolean truncated) {

        public long count(Severity severity) {
            return flags.stream().filter(f -> f.severity() == severity).count();
        }
    }

    private InclusiveLanguageChecker() {
    }

    public static Report check(String text) {
        if (text == null || text.isBlank()) {
            return new Report(List.of(), false);
        }
        boolean textCut = text.length() > MAX_CHARS;
        String scanned = textCut ? text.substring(0, MAX_CHARS) : text;

        List<LanguageFlag> candidates = new ArrayList<>();
        boolean candidatesCut = false;
        collect:
        for (LanguageRule rule : LanguageRules.ALL) {
            Matcher matcher = rule.pattern().matcher(scanned);
            while (matcher.find()) {
                if (matcher.end() == matcher.start()) {
                    continue;
                }
                if (candidates.size() >= MAX_CANDIDATES) {
                    candidatesCut = true;
                    break collect;
                }
                candidates.add(new LanguageFlag(rule.id(), rule.category(), rule.severity(), matcher.group(),
                        matcher.start(), matcher.end(), rule.message(), rule.suggestion()));
            }
        }

        candidates.sort(Comparator.comparingInt(LanguageFlag::start)
                .thenComparing(Comparator.comparingInt((LanguageFlag f) -> f.end() - f.start()).reversed()));

        List<LanguageFlag> chosen = new ArrayList<>();
        boolean flagsCut = false;
        int lastEnd = 0;
        for (LanguageFlag flag : candidates) {
            if (flag.start() < lastEnd) {
                continue;
            }
            if (chosen.size() == MAX_FLAGS) {
                flagsCut = true;
                break;
            }
            chosen.add(flag);
            lastEnd = flag.end();
        }
        return new Report(List.copyOf(chosen), textCut || candidatesCut || flagsCut);
    }
}