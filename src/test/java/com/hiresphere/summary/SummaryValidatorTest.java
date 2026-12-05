package com.hiresphere.summary;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SummaryValidatorTest {

    private static final String SHEET = """
            job_title: Java Backend Developer
            skills_status: SCORED
            job_skills_total: 3
            skills_matched_count: 2
            skills_missing_count: 1
            skills_matched: Java; Spring Boot
            skills_missing: PostgreSQL
            experience_status: BELOW
            candidate_experience_years: 2
            job_min_years: 3
            experience_shortfall_years: 1
            location_status: DIFFERENT_CITY
            past_roles: Backend Developer; QA Intern 99
            cover_letter_provided: yes""";
    private static final String COVER = "I enjoy building APIs with Java and Docker and led a team of 5.";

    private static final String OVERVIEW = "The candidate lists 2 of the 3 skills the job asks for. They have 2 years of experience and the job asks for 3 years.";
    private static final List<String> MATCHES = List.of("Skills on the profile that the job lists: Java and Spring Boot.");
    private static final List<String> GAPS = List.of("Skills the job lists that are not on the profile: PostgreSQL.");
    private static final List<String> LETTER = List.of("The candidate says they enjoy building APIs with Java and Docker.");

    private final SummaryValidator validator = new SummaryValidator(
            () -> List.of("Java", "Spring Boot", "PostgreSQL", "Docker", "Kubernetes", "Go", "Rust"));

    private SummaryValidator.Outcome check(String overview, List<String> matches, List<String> gaps, List<String> letter) {
        return validator.validate(overview, matches, gaps, letter, SHEET, COVER);
    }

    private SummaryValidator.Outcome withMatch(String sentence) {
        return check(OVERVIEW, List.of(sentence), GAPS, LETTER);
    }

    private void assertRejected(SummaryValidator.Outcome outcome, String reasonPart) {
        assertThat(outcome.ok()).isFalse();
        assertThat(outcome.problem()).contains(reasonPart);
        assertThat(outcome.draft()).isNull();
    }

    // ---------- sahi jawab ----------

    @Test
    void aNeutralSummaryShouldPassAndComeBackTidied() {
        SummaryValidator.Outcome o = check("  " + OVERVIEW + "  ", MATCHES, List.of(GAPS.get(0), "  "), LETTER);

        assertThat(o.ok()).isTrue();
        assertThat(o.draft().overview()).isEqualTo(OVERVIEW);
        assertThat(o.draft().gaps()).isEqualTo(GAPS);   // khali item hat gaya
        assertThat(o.draft().coverLetter()).isEqualTo(LETTER);
    }

    @Test
    void anAnswerWithoutAnyListsShouldPassWhenTheCoverLetterIsNotDescribed() {
        assertThat(check(OVERVIEW, null, null, null).ok()).isTrue();
        assertThat(check(OVERVIEW, List.of(), List.of(), List.of()).ok()).isTrue();
    }

    @Test
    void ordinaryWordsThatAreAlsoSkillNamesShouldBeIgnored() {
        assertThat(withMatch("Go through the profile for the details.").ok()).isTrue();
    }

    @Test
    void theCoverLetterMayBeQuotedForSkillsItMentions() {
        assertThat(check(OVERVIEW, MATCHES, GAPS, List.of("In the cover letter, they describe work with Docker.")).ok()).isTrue();
    }

    // ---------- numbers ----------

    @Test
    void aNumberThatIsNotACountOrYearsFactShouldBeRejected() {
        assertRejected(withMatch("The candidate has 5 years of experience."), "invented number 5");
        assertRejected(withMatch("The candidate is a 92% match."), "invented number 92");
    }

    @Test
    void aNumberFromTheCoverLetterOrARoleTitleMustNotCountAsAFact() {
        assertRejected(check(OVERVIEW, MATCHES, GAPS, List.of("The candidate says they led a team of 5.")), "invented number 5");
        assertRejected(withMatch("The candidate has worked as a QA Intern 99."), "invented number 99");
    }

    // ---------- faisla, salah, negative bhasha ----------

    @Test
    void judgmentsRecommendationsAndRatingsShouldBeRejected() {
        for (String bad : new String[]{"The candidate is a strong fit for the role.", "We recommend an interview.",
                "They should be shortlisted.", "This is an excellent profile.", "A poor match overall.",
                "The candidate ranks highly.", "An ideal profile for the job.", "They are a promising applicant.",
                "The candidate should be hired.", "The candidate is not a fit.", "The best of the applicants.",
                "A great background.", "This is a red flag."}) {
            assertThat(withMatch(bad).ok()).as(bad).isFalse();
        }
    }

    @Test
    void negativeWordingAboutTheCandidateShouldBeRejected() {
        assertRejected(withMatch("The candidate lacks PostgreSQL."), "negative wording");
        assertRejected(withMatch("They fail to list a database."), "negative wording");
        assertRejected(withMatch("They are unable to work onsite."), "negative wording");
    }

    // ---------- pronouns aur personal baatein ----------

    @Test
    void gendereredPronounsShouldBeRejectedButTheyAndTheirAreFine() {
        assertRejected(withMatch("He has worked with Java."), "pronoun");
        assertRejected(withMatch("She lists Spring Boot."), "pronoun");
        assertRejected(withMatch("The candidate lists his skills."), "pronoun");
        assertThat(withMatch("They list Java and their city is on the profile.").ok()).isTrue();
    }

    @Test
    void personalAttributesShouldBeRejected() {
        assertRejected(withMatch("The candidate is a woman with Java skills."), "personal attribute");
        assertRejected(withMatch("Their age is not shown."), "personal attribute");
        assertRejected(withMatch("The candidate is married."), "personal attribute");
    }

    // ---------- skills ----------

    @Test
    void aSkillThatIsNotInTheFactsOrTheCoverLetterShouldBeRejected() {
        assertRejected(withMatch("The candidate lists Kubernetes."), "Kubernetes");
    }

    // ---------- cover letter ----------

    @Test
    void sentencesAboutTheCoverLetterMustBeClearlyAttributed() {
        assertRejected(check(OVERVIEW, MATCHES, GAPS, List.of("They enjoy building APIs with Java.")), "must start");
    }

    @Test
    void aCoverLetterThatWasNotProvidedMustNotBeDescribedOrMentioned() {
        String sheetNo = SHEET.replace("cover_letter_provided: yes", "cover_letter_provided: no");

        assertRejected(validator.validate(OVERVIEW, MATCHES, GAPS, LETTER, sheetNo, ""), "not provided");
        assertRejected(validator.validate("The candidate's cover letter shows Java skills.", MATCHES, GAPS, List.of(), sheetNo, ""),
                "not provided");
        assertThat(validator.validate(OVERVIEW, MATCHES, GAPS, List.of(), sheetNo, null).ok()).isTrue();
    }

    // ---------- common checks aur shape ----------

    @Test
    void markupLinksContactDetailsAndForeignTextShouldBeRejected() {
        assertRejected(withMatch("**Java** is listed."), "'*'");
        assertRejected(withMatch("Mail asha@x.com for more."), "'@'");
        assertRejected(withMatch("See https://example.com."), "link");
        assertRejected(withMatch("Call 98765 43210 for details."), "contact details");
        assertRejected(withMatch("आपके पास Java का अच्छा अनुभव है"), "English");
    }

    @Test
    void anEmptyOverviewShouldBeRejected() {
        assertRejected(check("  ", MATCHES, GAPS, LETTER), "overview");
        assertRejected(check(null, MATCHES, GAPS, LETTER), "overview");
    }

    @Test
    void tooManyItemsOrTooLongSentencesShouldBeRejected() {
        assertRejected(check(OVERVIEW, List.of("a1.", "b1.", "c1.", "d1."), GAPS, LETTER), "more than 3");
        assertRejected(check(OVERVIEW, MATCHES, List.of("a1.", "b1.", "c1.", "d1."), LETTER), "more than 3");
        assertRejected(check(OVERVIEW, MATCHES, GAPS, List.of("The candidate says a.", "The candidate says b.", "The candidate says c.")),
                "more than 2");
        assertRejected(check("word ".repeat(80), MATCHES, GAPS, LETTER), "too long");
        assertRejected(withMatch("word ".repeat(40)), "too long");
    }
}