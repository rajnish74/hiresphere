package com.hiresphere.ai.validate;

import com.hiresphere.ai.resume.PiiRedactor;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CommonTextChecks {

    private static final String BAD_CHARS = "<>@*`";
    private static final Pattern LEADING_HASH = Pattern.compile("(?:^|\\s)#");
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private CommonTextChecks() {
    }

    public static String firstProblem(String text) {
        for (char c : BAD_CHARS.toCharArray()) {
            if (text.indexOf(c) >= 0) {
                return "contains the character '" + c + "'";
            }
        }
        if (LEADING_HASH.matcher(text).find()) {
            return "contains the character '#'";
        }
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("http") || lower.contains("www.")) {
            return "contains a link";
        }
        if (PiiRedactor.redact(text).total() > 0) {
            return "contains contact details";
        }
        if (text.codePoints().anyMatch(cp -> Character.getType(cp) == Character.OTHER_SYMBOL)) {
            return "contains an emoji or a symbol";
        }
        long letters = text.codePoints().filter(Character::isLetter).count();
        long outside = text.codePoints().filter(cp -> Character.isLetter(cp) && cp > 127).count();
        if (letters > 0 && (double) outside / letters > 0.1) {
            return "is not mostly English";
        }
        return null;
    }

    public static Set<String> digitsIn(String text) {
        Set<String> found = new HashSet<>();
        Matcher m = DIGITS.matcher(text == null ? "" : text);
        while (m.find()) {
            found.add(m.group());
        }
        return found;
    }

    public static String tidy(String text) {
        return text == null ? "" : text.strip().replaceAll("\\s+", " ");
    }
}