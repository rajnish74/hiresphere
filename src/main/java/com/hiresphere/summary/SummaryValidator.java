package com.hiresphere.summary;

import com.hiresphere.ai.skills.InventedSkillCheck;
import com.hiresphere.ai.skills.KnownSkillSource;
import com.hiresphere.ai.validate.CommonTextChecks;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;


@Component
@RequiredArgsConstructor
public class SummaryValidator {

    static final int MAX_OVERVIEW = 320;
    static final int MAX_ITEM = 180;
    static final int MAX_COVER = 220;
    static final int MAX_ITEMS = 3;
    static final int MAX_COVER_ITEMS = 2;

    private static final Pattern JUDGMENT = Pattern.compile("(?i)\\b(?:recommend\\w*|shortlist\\w*|reject\\w*|hire|hired|"
            + "hires|suitable|unsuitable|ideal|perfect|excellent|outstanding|impressive|exceptional|superb|poor|weak\\w*|"
            + "best|strongest|unqualified|underqualified|overqualified|rank\\w*|scor\\w*|rating|red\\s+flags?|promising|"
            + "talented|great|(?:good|bad|strong|weak)\\s+fit|not\\s+a\\s+fit)\\b");
    private static final Pattern NEGATIVE = Pattern.compile("(?i)\\b(?:lacks?|lacking|fails?|failed|inadequate|"
            + "insufficient|struggl\\w*|unable|incapable|deficien\\w*)\\b");
    private static final Pattern PRONOUN = Pattern.compile("(?i)\\b(?:he|his|him|himself|she|hers?|herself)\\b");
    private static final Pattern SENSITIVE = Pattern.compile("(?i)\\b(?:age|aged|gender|male|female|woman|women|"
            + "religion|religious|caste|marital|married|nationality|pregnan\\w*|disabled|disability)\\b");
    private static final Pattern COVER_START = Pattern.compile("(?i)^(?:the candidate says|in the cover letter)\\b.*");
    private static final Pattern COVER_MENTION = Pattern.compile("(?i)\\bcover\\s+letter\\b");

    /** Ye lines kisi aur ki likhi hain: unke digits "asli fact" nahi maane jate. */
    private static final Set<String> FREE_TEXT_KEYS = Set.of("job_title", "past_roles");

    public record Outcome(SummaryDraft draft, String problem) {
        public boolean ok() {
            return problem == null;
        }

        static Outcome accepted(SummaryDraft draft) {
            return new Outcome(draft, null);
        }

        static Outcome rejected(String problem) {
            return new Outcome(null, problem);
        }
    }

    private final KnownSkillSource knownSkills;

    public Outcome validate(String overview, List<String> matches, List<String> gaps, List<String> coverLetter,
                            String factSheet, String coverLetterText) {
        String cleanOverview = CommonTextChecks.tidy(overview);
        List<String> cleanMatches = tidyAll(matches);
        List<String> cleanGaps = tidyAll(gaps);
        List<String> cleanCover = tidyAll(coverLetter);
        boolean coverProvided = coverLetterText != null && !coverLetterText.isBlank();

        if (cleanOverview.isEmpty()) {
            return Outcome.rejected("the overview is empty");
        }
        if (cleanMatches.size() > MAX_ITEMS || cleanGaps.size() > MAX_ITEMS) {
            return Outcome.rejected("more than " + MAX_ITEMS + " items");
        }
        if (cleanCover.size() > MAX_COVER_ITEMS) {
            return Outcome.rejected("more than " + MAX_COVER_ITEMS + " sentences about the cover letter");
        }
        if (cleanOverview.length() > MAX_OVERVIEW || cleanMatches.stream().anyMatch(s -> s.length() > MAX_ITEM)
                || cleanGaps.stream().anyMatch(s -> s.length() > MAX_ITEM)
                || cleanCover.stream().anyMatch(s -> s.length() > MAX_COVER)) {
            return Outcome.rejected("a sentence is too long");
        }
        if (!coverProvided && !cleanCover.isEmpty()) {
            return Outcome.rejected("describes a cover letter that was not provided");
        }
        for (String sentence : cleanCover) {
            if (!COVER_START.matcher(sentence).matches()) {
                return Outcome.rejected("a cover letter sentence must start with 'The candidate says' or 'In the cover letter'");
            }
        }

        String sheet = factSheet == null ? "" : factSheet;
        String allowedForSkills = sheet + "\n" + (coverLetterText == null ? "" : coverLetterText);
        Set<String> allowedNumbers = allowedNumbers(sheet);

        List<String> all = new ArrayList<>();
        all.add(cleanOverview);
        all.addAll(cleanMatches);
        all.addAll(cleanGaps);
        all.addAll(cleanCover);
        for (String text : all) {
            String problem = check(text, allowedNumbers, allowedForSkills);
            if (problem != null) {
                return Outcome.rejected(problem);
            }
        }
        if (!coverProvided) {
            for (String text : all) {
                if (COVER_MENTION.matcher(text).find()) {
                    return Outcome.rejected("mentions a cover letter that was not provided");
                }
            }
        }
        return Outcome.accepted(new SummaryDraft(cleanOverview, cleanMatches, cleanGaps, cleanCover));
    }

    private String check(String text, Set<String> allowedNumbers, String allowedForSkills) {
        String common = CommonTextChecks.firstProblem(text);
        if (common != null) {
            return common;
        }
        for (String number : CommonTextChecks.digitsIn(text)) {
            if (!allowedNumbers.contains(number)) {
                return "invented number " + number;
            }
        }
        if (JUDGMENT.matcher(text).find()) {
            return "judges or recommends: " + JUDGMENT.matcher(text).results().findFirst().orElseThrow().group();
        }
        if (NEGATIVE.matcher(text).find()) {
            return "negative wording: " + NEGATIVE.matcher(text).results().findFirst().orElseThrow().group();
        }
        if (PRONOUN.matcher(text).find()) {
            return "uses a gendered pronoun";
        }
        if (SENSITIVE.matcher(text).find()) {
            return "mentions a personal attribute";
        }
        Optional<String> invented = InventedSkillCheck.find(text, allowedForSkills, knownSkills.names());
        return invented.map(name -> "mentions a skill that is not in the facts: " + name).orElse(null);
    }

    private static Set<String> allowedNumbers(String factSheet) {
        Set<String> allowed = new HashSet<>();
        factSheet.lines().forEach(line -> {
            int colon = line.indexOf(':');
            if (colon < 0 || FREE_TEXT_KEYS.contains(line.substring(0, colon).strip())) {
                return;
            }
            allowed.addAll(CommonTextChecks.digitsIn(line.substring(colon + 1)));
        });
        return allowed;
    }

    private static List<String> tidyAll(List<String> items) {
        return items == null ? List.of()
                : items.stream().map(CommonTextChecks::tidy).filter(s -> !s.isEmpty()).toList();
    }
}