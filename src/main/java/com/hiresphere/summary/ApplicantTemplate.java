package com.hiresphere.summary;

import com.hiresphere.match.MatchBreakdown;
import com.hiresphere.match.MatchBreakdown.Experience;
import com.hiresphere.match.MatchBreakdown.ExperienceStatus;
import com.hiresphere.match.MatchBreakdown.LocationStatus;
import com.hiresphere.match.MatchBreakdown.Skills;

import java.util.ArrayList;
import java.util.List;


public final class ApplicantTemplate {

    private static final int MAX_NAMES = 5;

    private ApplicantTemplate() {
    }

    public static SummaryDraft build(MatchBreakdown b) {
        return new SummaryDraft(overview(b), matches(b), gaps(b), List.of());
    }

    private static String overview(MatchBreakdown b) {
        Skills s = b.skills();
        int matched = s.matched().size();
        int total = matched + s.missing().size();
        String first = switch (s.status()) {
            case NO_JOB_SKILLS -> "This job does not list any skills to compare.";
            case NO_CANDIDATE_SKILLS -> "The candidate has not listed any skills on their profile.";
            case SCORED -> {
                if (matched == total) {
                    yield total == 1 ? "The candidate lists the skill the job asks for."
                            : "The candidate lists all " + total + " skills the job asks for.";
                }
                if (matched == 0) {
                    yield total == 1 ? "The skill the job asks for is not on the candidate's profile."
                            : "None of the " + total + " skills the job asks for are on the candidate's profile.";
                }
                yield "The candidate lists " + matched + " of the " + total + " skills the job asks for.";
            }
        };

        Experience e = b.experience();
        if (e.candidateYears() == null) {
            return first;
        }
        return e.requiredMinYears() > 0
                ? first + " They have " + years(e.candidateYears()) + " of experience and the job asks for "
                + years(e.requiredMinYears()) + "."
                : first + " They have " + years(e.candidateYears()) + " of experience.";
    }

    private static List<String> matches(MatchBreakdown b) {
        List<String> out = new ArrayList<>();
        if (!b.skills().matched().isEmpty()) {
            out.add("Skills on the profile that the job lists: " + names(b.skills().matched()) + ".");
        }
        Experience e = b.experience();
        if (e.status() == ExperienceStatus.MEETS && e.candidateYears() != null && e.requiredMinYears() > 0) {
            out.add("Their " + years(e.candidateYears()) + " of experience meets the " + years(e.requiredMinYears())
                    + " the job asks for.");
        }
        if (b.location().status() == LocationStatus.REMOTE) {
            out.add("The job is remote.");
        } else if (b.location().status() == LocationStatus.SAME_CITY) {
            out.add("The candidate's city matches the job's city.");
        }
        return List.copyOf(out);
    }

    private static List<String> gaps(MatchBreakdown b) {
        List<String> out = new ArrayList<>();
        if (!b.skills().missing().isEmpty()) {
            out.add("Skills the job lists that are not on the profile: " + names(b.skills().missing()) + ".");
        }
        Experience e = b.experience();
        if (e.status() == ExperienceStatus.BELOW && e.candidateYears() != null) {
            out.add("They have " + years(e.candidateYears()) + " of experience and the job asks for "
                    + years(e.requiredMinYears()) + ".");
        }
        if (e.status() == ExperienceStatus.UNKNOWN) {
            out.add("Years of experience are not shown on the profile.");
        }
        if (b.location().status() == LocationStatus.DIFFERENT_CITY) {
            out.add("The candidate's city is different from the job's city.");
        }
        return List.copyOf(out);
    }

    static String names(List<String> list) {
        if (list.size() > MAX_NAMES) {
            return String.join(", ", list.subList(0, MAX_NAMES)) + " and more";
        }
        if (list.size() == 1) {
            return list.get(0);
        }
        return String.join(", ", list.subList(0, list.size() - 1)) + " and " + list.get(list.size() - 1);
    }

    static String years(int n) {
        return n == 1 ? "1 year" : n + " years";
    }
}