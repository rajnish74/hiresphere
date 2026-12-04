package com.hiresphere.job.language;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class LanguageRulesTest {

    @Test
    void everyRuleShouldHaveAUniqueIdAndAMessageAndASuggestion() {
        Set<String> ids = new HashSet<>();
        for (LanguageRule rule : LanguageRules.ALL) {
            assertThat(ids.add(rule.id())).as("duplicate id " + rule.id()).isTrue();
            assertThat(rule.message()).as(rule.id()).isNotBlank();
            assertThat(rule.suggestion()).as(rule.id()).isNotBlank();
            assertThat(rule.category()).as(rule.id()).isNotNull();
            assertThat(rule.severity()).as(rule.id()).isNotNull();
        }
    }

    @Test
    void noRuleShouldMatchAnEmptyString() {
        for (LanguageRule rule : LanguageRules.ALL) {
            assertThat(rule.pattern().matcher("").find()).as(rule.id()).isFalse();
        }
    }

    @Test
    void everyRuleShouldHaveAtLeastOnePositiveExampleSoNoRuleIsUntested() {
        Set<String> tested = InclusiveLanguageCheckerTest.positives().map(a -> (String) a.get()[1])
                .collect(Collectors.toSet());
        List<String> untested = LanguageRules.ALL.stream().map(LanguageRule::id).filter(id -> !tested.contains(id)).toList();

        assertThat(untested).as("rules without a positive example").isEmpty();
    }
}