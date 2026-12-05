package com.hiresphere.summary;

import com.hiresphere.job.entity.WorkMode;
import com.hiresphere.match.JobFacts;
import com.hiresphere.match.MatchBreakdown;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicantTemplateTest {

    private static final List<String> JOB_SKILLS = List.of("Java", "Spring Boot", "PostgreSQL");

    private static JobFacts job(List<String> skills, Integer minYears, WorkMode mode) {
        return new JobFacts(10L, "Java Developer", "Acme", "Pune", mode, minYears, null, skills);
    }

    private static ApplicantFacts applicant(Set<String> skills, Integer years, String city) {
        return new ApplicantFacts(skills, years, city, List.of("Backend Developer"), "I like APIs.", true);
    }

    private static SummaryDraft draft(JobFacts job, ApplicantFacts a) {
        return ApplicantTemplate.build(ApplicantMatch.breakdown(job, a));
    }

    @Test
    void aMixedApplicationShouldListWhatMatchesAndWhatIsNotOnTheProfile() {
        SummaryDraft d = draft(job(JOB_SKILLS, 3, WorkMode.HYBRID), applicant(Set.of("java", "spring boot", "sql"), 2, "Patna"));

        assertThat(d.overview()).isEqualTo("The candidate lists 2 of the 3 skills the job asks for. "
                + "They have 2 years of experience and the job asks for 3 years.");
        assertThat(d.matches()).containsExactly("Skills on the profile that the job lists: Java and Spring Boot.");
        assertThat(d.gaps()).containsExactly("Skills the job lists that are not on the profile: PostgreSQL.",
                "They have 2 years of experience and the job asks for 3 years.",
                "The candidate's city is different from the job's city.");
        assertThat(d.coverLetter()).isEmpty();
    }

    @Test
    void anApplicationThatMeetsEverythingShouldHaveMatchesAndNoGaps() {
        SummaryDraft d = draft(job(List.of("Java", "Spring Boot"), 3, WorkMode.REMOTE),
                applicant(Set.of("java", "spring boot"), 5, null));

        assertThat(d.overview()).isEqualTo("The candidate lists all 2 skills the job asks for. "
                + "They have 5 years of experience and the job asks for 3 years.");
        assertThat(d.matches()).containsExactly("Skills on the profile that the job lists: Java and Spring Boot.",
                "Their 5 years of experience meets the 3 years the job asks for.", "The job is remote.");
        assertThat(d.gaps()).isEmpty();
    }

    @Test
    void noOverlapShouldSaySoPlainly() {
        assertThat(draft(job(JOB_SKILLS, 0, WorkMode.ONSITE), applicant(Set.of("photoshop"), null, "Pune")).overview())
                .isEqualTo("None of the 3 skills the job asks for are on the candidate's profile.");
        assertThat(draft(job(List.of("Java"), 0, WorkMode.ONSITE), applicant(Set.of("photoshop"), null, null)).overview())
                .isEqualTo("The skill the job asks for is not on the candidate's profile.");
        assertThat(draft(job(List.of("Java"), 0, WorkMode.ONSITE), applicant(Set.of("java"), null, null)).overview())
                .isEqualTo("The candidate lists the skill the job asks for.");
    }

    @Test
    void anApplicantWithNothingFilledInShouldGetNeutralNotes() {
        SummaryDraft d = draft(job(JOB_SKILLS, 3, WorkMode.ONSITE), new ApplicantFacts(Set.of(), null, null, null, null, false));

        assertThat(d.overview()).isEqualTo("The candidate has not listed any skills on their profile.");
        assertThat(d.matches()).isEmpty();
        assertThat(d.gaps()).containsExactly("Skills the job lists that are not on the profile: Java, Spring Boot and PostgreSQL.",
                "Years of experience are not shown on the profile.");
    }

    @Test
    void aJobWithoutSkillsShouldSayThereIsNothingToCompare() {
        assertThat(draft(job(List.of(), 0, WorkMode.REMOTE), applicant(Set.of("java"), 2, null)).overview())
                .isEqualTo("This job does not list any skills to compare. They have 2 years of experience.");
    }

    @Test
    void aLongListOfSkillsShouldBeShortenedAndOneYearShouldNotBePlural() {
        List<String> seven = List.of("Alpha", "Bravo", "Charlie", "Delta", "Echo", "Foxtrot", "Golf");

        SummaryDraft d = draft(job(seven, 1, WorkMode.REMOTE), applicant(Set.of(), 1, null));

        assertThat(d.gaps().get(0)).isEqualTo("Skills the job lists that are not on the profile: Alpha, Bravo, Charlie, Delta, Echo and more.");
        assertThat(d.overview()).contains("They have 1 year of experience and the job asks for 1 year.");
    }

    @Test
    void theTemplateShouldAlwaysPassTheSameCheckAsTheAiText() {
        List<String> catalogue = List.of("Java", "Spring Boot", "PostgreSQL", "Alpha", "Bravo", "Charlie", "Delta", "Echo",
                "Foxtrot", "Golf", "Photoshop");
        SummaryValidator validator = new SummaryValidator(() -> catalogue);
        List<List<String>> jobs = List.of(List.of(), List.of("Java"), JOB_SKILLS, catalogue.subList(3, 10));
        List<Set<String>> candidates = List.of(Set.of(), Set.of("java"), Set.of("java", "spring boot", "postgresql"),
                Set.of("photoshop", "java"));

        for (List<String> jobSkills : jobs) {
            for (Set<String> mine : candidates) {
                for (WorkMode mode : WorkMode.values()) {
                    for (Integer years : new Integer[]{null, 0, 2, 6}) {
                        for (String city : new String[]{null, "Pune", "Patna"}) {
                            JobFacts j = job(jobSkills, 3, mode);
                            ApplicantFacts a = applicant(mine, years, city);
                            MatchBreakdown b = ApplicantMatch.breakdown(j, a);
                            SummaryDraft d = ApplicantTemplate.build(b);

                            SummaryValidator.Outcome o = validator.validate(d.overview(), d.matches(), d.gaps(),
                                    d.coverLetter(), ApplicantFactSheet.build(b, a, j.title()), a.coverLetter());

                            assertThat(o.ok()).as("%s vs %s, %s, %s years, %s: %s", mine, jobSkills, mode, years, city, o.problem())
                                    .isTrue();
                        }
                    }
                }
            }
        }
    }

    @Test
    void theTemplateShouldNeverJudgeOrRankAnyone() {
        SummaryDraft d = draft(job(JOB_SKILLS, 3, WorkMode.HYBRID), applicant(Set.of("java"), 1, "Patna"));
        String all = String.join(" ", d.overview(), String.join(" ", d.matches()), String.join(" ", d.gaps())).toLowerCase();

        assertThat(all).doesNotContain("recommend", "reject", "hire", "shortlist", "good fit", "weak", "strong", "score", "rank");
    }
}