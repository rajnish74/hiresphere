package com.hiresphere.ai.validate;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CommonTextChecksTest {

    @Test
    void ordinaryEnglishShouldPassIncludingSkillNamesWithSymbols() {
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("Strong C# and F# skills, Node.js, C++ and 2 years of Java.")).isNull();
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("A caf\u00e9-style team.")).isNull();
    }

    @Test
    void markupAndSymbolsShouldBeReported() {
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("**Bold** text")).contains("'*'");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("Mail a@b.com")).contains("'@'");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("Use <b>tags</b>")).contains("'<'");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("Use `code`")).contains("'`'");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("# Heading")).contains("'#'");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("Join us #hiring")).contains("'#'");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("A fine team \uD83D\uDE00")).contains("emoji");
    }

    @Test
    void linksAndContactDetailsShouldBeReported() {
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("See https://example.com")).contains("link");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("See www.example.com")).contains("link");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("Call 98765 43210 today")).contains("contact details");
    }

    @Test
    void textThatIsNotMostlyEnglishShouldBeReported() {
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.firstProblem("आपके पास Java का अच्छा अनुभव होना चाहिए")).contains("English");
    }

    @Test
    void digitsShouldBeCollectedAsWholeNumbers() {
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.digitsIn("2 of 13 skills in 2019")).containsExactlyInAnyOrder("2", "13", "2019");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.digitsIn(null)).isEmpty();
    }

    @Test
    void tidyShouldTrimCollapseAndAcceptNull() {
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.tidy("  a   b \n c ")).isEqualTo("a b c");
        assertThat(com.hiresphere.ai.validate.CommonTextChecks.tidy(null)).isEmpty();
    }
}