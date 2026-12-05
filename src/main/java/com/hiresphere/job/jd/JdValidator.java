package com.hiresphere.job.jd;

import com.hiresphere.ai.resume.PiiRedactor;
import com.hiresphere.ai.skills.InventedSkillCheck;
import com.hiresphere.ai.skills.KnownSkillSource;

import com.hiresphere.job.language.InclusiveLanguageChecker;
import com.hiresphere.job.language.LanguageFlag;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class JdValidator {

    static final int MAX_ABOUT = 700;
    static final int MAX_ITEM = 220;

    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final String BAD_CHARS = "<>@*`";

    /** Markdown heading ya hashtag: "# Title", " #1". "C#" ya "F#" mein # shabd ke andar hai, to nahi pakda jata. */
    private static final Pattern LEADING_HASH = Pattern.compile("(?:^|\\s)#");

    private static final Pattern MONEY = Pattern.compile("[₹$€£]");
    private static final Pattern CLAIM = Pattern.compile("(?i)\\b(?:salary|salaries|ctc|lpa|stipend|compensation|bonus|"
            + "bonuses|equity|esop|incentives?|per annum|insurance|stock options|free lunch|unlimited leave|relocation)\\b");
    private static final Pattern REMOTE = Pattern.compile("(?i)\\bremote(?:ly)?\\b");

    public record Outcome(JdDraft draft, String problem) {
        public boolean ok() {
            return problem == null;
        }

        static Outcome accepted(JdDraft draft) {
            return new Outcome(draft, null);
        }

        static Outcome rejected(String problem) {
            return new Outcome(null, problem);
        }
    }

    private final KnownSkillSource knownSkills;

    public Outcome validate(String about, List<String> responsibilities, List<String> requirements,
                            List<String> niceToHave, String briefSheet) {
        String cleanAbout = tidy(about);
        List<String> resp = tidyAll(responsibilities);
        List<String> req = tidyAll(requirements);
        List<String> nice = tidyAll(niceToHave);

        if (cleanAbout.isEmpty()) {
            return Outcome.rejected("the about section is empty");
        }
        if (resp.size() < 3 || resp.size() > 8) {
            return Outcome.rejected("responsibilities must have 3 to 8 items, found " + resp.size());
        }
        if (req.size() < 3 || req.size() > 8) {
            return Outcome.rejected("requirements must have 3 to 8 items, found " + req.size());
        }
        if (nice.size() > 5) {
            return Outcome.rejected("nice-to-have has more than 5 items");
        }
        if (cleanAbout.length() > MAX_ABOUT || Stream3.any(resp, req, nice, s -> s.length() > MAX_ITEM)) {
            return Outcome.rejected("a section is too long");
        }

        String sheet = briefSheet == null ? "" : briefSheet;
        String sheetLower = sheet.toLowerCase(Locale.ROOT);
        Set<String> allowedNumbers = digitsIn(sheet);
        boolean remoteAllowed = sheetLower.contains("remote") || sheetLower.contains("hybrid");

        List<String> all = new ArrayList<>();
        all.add(cleanAbout);
        all.addAll(resp);
        all.addAll(req);
        all.addAll(nice);

        for (String text : all) {
            String problem = check(text, allowedNumbers, sheet, sheetLower, remoteAllowed);
            if (problem != null) {
                return Outcome.rejected(problem);
            }
        }

        JdDraft draft = new JdDraft(cleanAbout, resp, req, nice);

        for (LanguageFlag flag : InclusiveLanguageChecker.check(JdText.assemble(draft)).flags()) {
            if (flag.severity() != LanguageFlag.Severity.LOW) {
                return Outcome.rejected("wording that can exclude people: " + flag.matched());
            }
        }

        return Outcome.accepted(draft);
    }

    private String check(String text, Set<String> allowedNumbers, String sheet, String sheetLower,
                         boolean remoteAllowed) {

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

        if (mostlyNotEnglish(text)) {
            return "is not mostly English";
        }

        if (MONEY.matcher(text).find() && !MONEY.matcher(sheet).find()) {
            return "mentions money that is not in the brief";
        }

        Matcher claim = CLAIM.matcher(text);

        while (claim.find()) {
            String word = claim.group().toLowerCase(Locale.ROOT);

            if (!sheetLower.contains(word)) {
                return "mentions pay or benefits that are not in the brief: " + word;
            }
        }

        Matcher numbers = DIGITS.matcher(text);

        while (numbers.find()) {
            if (!allowedNumbers.contains(numbers.group())) {
                return "invented number " + numbers.group();
            }
        }

        if (!remoteAllowed && REMOTE.matcher(text).find()) {
            return "mentions remote work but the brief does not";
        }

        Optional<String> invented = InventedSkillCheck.find(text, sheet, knownSkills.names());

        return invented.map(name -> "mentions a skill that is not in the brief: " + name).orElse(null);
    }

    private static boolean mostlyNotEnglish(String text) {
        long letters = text.codePoints().filter(Character::isLetter).count();
        long outside = text.codePoints().filter(cp -> Character.isLetter(cp) && cp > 127).count();

        return letters > 0 && (double) outside / letters > 0.1;
    }

    private static Set<String> digitsIn(String text) {
        Set<String> found = new HashSet<>();
        Matcher m = DIGITS.matcher(text);

        while (m.find()) {
            found.add(m.group());
        }

        return found;
    }

    private static String tidy(String text) {
        return text == null ? "" : text.strip().replaceAll("\\s+", " ");
    }

    private static List<String> tidyAll(List<String> items) {
        return items == null ? List.of() : items.stream()
                .map(JdValidator::tidy)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static final class Stream3 {
        static boolean any(List<String> a, List<String> b, List<String> c,
                           java.util.function.Predicate<String> test) {
            return a.stream().anyMatch(test) || b.stream().anyMatch(test) || c.stream().anyMatch(test);
        }
    }
}
