package com.hiresphere.summary;

import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.match.MatchBreakdown;
import com.hiresphere.match.MatchBreakdown.Experience;
import com.hiresphere.match.MatchBreakdown.Skills;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;


public final class ApplicantFactSheet {

    private static final String UNKNOWN = "unknown";

    private ApplicantFactSheet() {
    }

    public static String build(MatchBreakdown b, ApplicantFacts applicant, String jobTitle) {
        Skills s = b.skills();
        Experience e = b.experience();

        List<String> lines = new ArrayList<>();
        lines.add("job_title: " + oneLine(jobTitle, 100));
        lines.add("skills_status: " + s.status().name());
        lines.add("job_skills_total: " + (s.matched().size() + s.missing().size()));
        lines.add("skills_matched_count: " + s.matched().size());
        lines.add("skills_missing_count: " + s.missing().size());
        lines.add("skills_matched: " + list(s.matched(), 40));
        lines.add("skills_missing: " + list(s.missing(), 40));
        lines.add("experience_status: " + e.status().name());
        lines.add("candidate_experience_years: " + (e.candidateYears() == null ? UNKNOWN : String.valueOf(e.candidateYears())));
        lines.add("job_min_years: " + e.requiredMinYears());
        lines.add("experience_shortfall_years: " + e.shortfallYears());
        lines.add("location_status: " + b.location().status().name());
        lines.add("past_roles: " + list(applicant.pastRoleTitles(), 80));
        lines.add("cover_letter_provided: " + (applicant.hasCoverLetter() ? "yes" : "no"));
        return String.join("\n", lines);
    }

    private static String list(List<String> names, int max) {
        return names.isEmpty() ? "none"
                : names.stream().map(name -> oneLine(name, max)).collect(Collectors.joining("; "));
    }

    private static String oneLine(String value, int max) {
        if (value == null) {
            return UNKNOWN;
        }
        String clean = UntrustedText.clean(value, max).text()
                .replaceAll("\\s+", " ")
                .replace(';', ',')
                .replaceAll("<{3,}", "<<")
                .replaceAll(">{3,}", ">>")
                .strip();
        return clean.isEmpty() ? UNKNOWN : clean;
    }
}