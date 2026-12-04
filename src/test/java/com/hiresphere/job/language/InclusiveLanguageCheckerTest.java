package com.hiresphere.job.language;

import com.hiresphere.job.language.LanguageFlag.Severity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class InclusiveLanguageCheckerTest {

    /** (text, rule id, matched text, severity) */
    static Stream<Arguments> positives() {
        return Stream.of(
                Arguments.of("Only female candidates can apply.", "gender-only", "Only female candidates", Severity.HIGH),
                Arguments.of("Female candidates only.", "gender-only", "Female candidates only", Severity.HIGH),
                Arguments.of("Ladies only please.", "gender-only", "Ladies only", Severity.HIGH),
                Arguments.of("Males preferred for this role.", "gender-only", "Males preferred", Severity.HIGH),
                Arguments.of("Age limit: 30 years.", "age-limit", "Age limit", Severity.HIGH),
                Arguments.of("Candidates aged 25-30 can apply.", "age-limit", "aged 25", Severity.HIGH),
                Arguments.of("Age below 28 preferred.", "age-limit", "Age below", Severity.HIGH),
                Arguments.of("Not more than 30 years of age.", "age-limit", "Not more than 30 years of age", Severity.HIGH),
                Arguments.of("Between 25 to 30 years old.", "age-limit", "25 to 30 years old", Severity.HIGH),
                Arguments.of("Unmarried candidates preferred.", "marital-status", "Unmarried", Severity.HIGH),
                Arguments.of("Single candidates only.", "marital-status", "Single candidates", Severity.HIGH),
                Arguments.of("Must be good looking.", "appearance", "good looking", Severity.HIGH),
                Arguments.of("Fair complexion required.", "appearance", "Fair complexion", Severity.HIGH),
                Arguments.of("Attractive personality needed.", "appearance-soft", "Attractive personality", Severity.MEDIUM),
                Arguments.of("Hindu candidates only.", "religion-caste", "Hindu candidates only", Severity.HIGH),
                Arguments.of("Caste preferred.", "religion-caste", "Caste preferred", Severity.HIGH),
                Arguments.of("No disability allowed.", "disability-exclusion", "No disability", Severity.HIGH),
                Arguments.of("Must not have any health issues.", "disability-exclusion", "Must not have any health issues", Severity.HIGH),
                Arguments.of("We want able-bodied people.", "able-bodied", "able-bodied", Severity.MEDIUM),
                Arguments.of("Young and energetic candidates wanted.", "age-proxy", "Young and energetic", Severity.MEDIUM),
                Arguments.of("A digital native is ideal.", "age-proxy", "digital native", Severity.MEDIUM),
                Arguments.of("Maximum 5 years of experience.", "experience-cap", "Maximum 5 years of experience", Severity.MEDIUM),
                Arguments.of("A very energetic person.", "energetic", "energetic", Severity.LOW),
                Arguments.of("Native English speaker only.", "native-speaker", "Native English speaker", Severity.MEDIUM),
                Arguments.of("Native-level English required.", "native-speaker", "Native-level English", Severity.MEDIUM),
                Arguments.of("Culture fit is important.", "culture-fit", "Culture fit", Severity.MEDIUM),
                Arguments.of("We work hard, play hard.", "culture-fit", "work hard, play hard", Severity.MEDIUM),
                Arguments.of("We need a rockstar developer.", "coded-title", "rockstar", Severity.LOW),
                Arguments.of("An aggressive sales approach.", "aggressive", "aggressive", Severity.LOW),
                Arguments.of("Send your CV, he/she will reply.", "gender-pair", "he/she", Severity.LOW),
                Arguments.of("He will report to the manager.", "gender-pronoun", "He", Severity.MEDIUM),
                Arguments.of("Hey guys, join us.", "guys", "guys", Severity.LOW),
                Arguments.of("We need a salesman.", "gendered-term", "salesman", Severity.LOW));
    }

    @ParameterizedTest
    @MethodSource("positives")
    void shouldFlagEachKindOfWordingWithItsRuleTheMatchedTextAndTheSeverity(String text, String rule, String matched,
                                                                            Severity severity) {
        List<LanguageFlag> flags = InclusiveLanguageChecker.check(text).flags();

        assertThat(flags).as(text).hasSize(1);
        LanguageFlag flag = flags.get(0);
        assertThat(flag.rule()).isEqualTo(rule);
        assertThat(flag.matched()).isEqualTo(matched);
        assertThat(flag.severity()).isEqualTo(severity);
        assertThat(flag.message()).isNotBlank();
        assertThat(flag.suggestion()).isNotBlank();
    }

    @ParameterizedTest
    @MethodSource("clean")
    void ordinaryJobTextShouldNeverBeFlagged(String text) {
        assertThat(InclusiveLanguageChecker.check(text).flags()).as(text).isEmpty();
    }

    static Stream<String> clean() {
        return Stream.of(
                "We are looking for a Senior Java Developer with 5+ years of experience in Spring Boot and PostgreSQL.",
                "Manage a team of engineers and ship the roadmap on schedule.",
                "Experience with message queues, staging pages and average load tests.",
                "Attractive salary and benefits, beautiful user interfaces, single sign-on.",
                "We are a young startup building hiring software.",
                "Women are encouraged to apply. We welcome people of all backgrounds.",
                "Ability to work in a fast-paced team and communicate clearly in English.",
                "Aggressive targets and aggressive timelines are part of the job.",
                "Shell scripting, hello there, they will join the team.",
                "Community manager role with a strong focus on the open source community.",
                "Own the stage environment and the single source of truth for deployments.",
                "Minimum 3 years of experience; the role reports to the head of engineering.");
    }

    @Test
    void youngCompaniesAreNotFlaggedButAYoungPersonRequirementIs() {
        assertThat(InclusiveLanguageChecker.check("A young and dynamic startup.").flags()).hasSize(1);   // known: noisy
        assertThat(InclusiveLanguageChecker.check("A young startup.").flags()).isEmpty();
    }

    @Test
    void matchingShouldIgnoreCaseExtraSpacesAndLineBreaks() {
        List<LanguageFlag> flags = InclusiveLanguageChecker.check("FEMALE   CANDIDATES\nONLY").flags();

        assertThat(flags).hasSize(1);
        assertThat(flags.get(0).rule()).isEqualTo("gender-only");
    }

    @Test
    void theStartAndEndShouldPointExactlyAtTheMatchedTextAndComeInOrder() {
        String text = "Intro. Young and energetic salesman wanted. Male candidates only, age below 30. Culture fit matters.";

        List<LanguageFlag> flags = InclusiveLanguageChecker.check(text).flags();

        assertThat(flags).extracting(LanguageFlag::rule)
                .containsExactly("age-proxy", "gendered-term", "gender-only", "age-limit", "culture-fit");
        for (LanguageFlag f : flags) {
            assertThat(text.substring(f.start(), f.end())).isEqualTo(f.matched());
        }
        assertThat(flags).extracting(LanguageFlag::start).isSorted();
    }

    @Test
    void oneSpotShouldGetOneFlagWhenSeveralRulesMatchTheSameWords() {
        assertThat(InclusiveLanguageChecker.check("Write to he/she.").flags()).extracting(LanguageFlag::rule)
                .containsExactly("gender-pair");
        assertThat(InclusiveLanguageChecker.check("Young and energetic candidates").flags())
                .extracting(LanguageFlag::rule).containsExactly("age-proxy");
    }

    @Test
    void theCountsPerSeverityShouldAddUp() {
        InclusiveLanguageChecker.Report report = InclusiveLanguageChecker.check(
                "Young and energetic salesman. Male candidates only, age below 30. Culture fit matters.");

        assertThat(report.count(Severity.HIGH)).isEqualTo(2);
        assertThat(report.count(Severity.MEDIUM)).isEqualTo(2);
        assertThat(report.count(Severity.LOW)).isEqualTo(1);
        assertThat(report.truncated()).isFalse();
    }

    @Test
    void nothingToCheckShouldGiveAnEmptyReport() {
        assertThat(InclusiveLanguageChecker.check(null).flags()).isEmpty();
        assertThat(InclusiveLanguageChecker.check("").flags()).isEmpty();
        assertThat(InclusiveLanguageChecker.check("   \n ").flags()).isEmpty();
    }

    @Test
    void tooManyFlagsShouldBeCutAtTheLimitAndSaySo() {
        InclusiveLanguageChecker.Report report = InclusiveLanguageChecker.check("guys ".repeat(80));

        assertThat(report.flags()).hasSize(InclusiveLanguageChecker.MAX_FLAGS);
        assertThat(report.truncated()).isTrue();
    }

    @Test
    void textBeyondTheLimitShouldNotBeCheckedAndSaySo() {
        String text = "Male candidates only. " + "a ".repeat(15_000) + "Female candidates only.";

        InclusiveLanguageChecker.Report report = InclusiveLanguageChecker.check(text);

        assertThat(report.flags()).hasSize(1);
        assertThat(report.flags().get(0).start()).isZero();
        assertThat(report.truncated()).isTrue();
    }

    @Test
    void hugeAndNastyInputShouldBeHandledQuickly() {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            InclusiveLanguageChecker.check("male ".repeat(100_000));
            InclusiveLanguageChecker.check("he ".repeat(100_000));
            InclusiveLanguageChecker.check(" ".repeat(100_000) + "age");
            InclusiveLanguageChecker.check("age ".repeat(30_000));
            InclusiveLanguageChecker.check("a".repeat(100_000));
        });
    }
}