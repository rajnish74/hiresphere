package com.hiresphere.job.language;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LanguageCheckServiceTest {

    private final LanguageCheckService service = new LanguageCheckService();

    @Test
    void shouldReturnTheFlagsWithTheirCountsAndTheCleanedText() {
        LanguageCheckResponse r = service.check(7L, "We need a young and energetic salesman. Male candidates only.");

        assertThat(r.flags()).extracting(LanguageFlag::rule).containsExactly("age-proxy", "gendered-term", "gender-only");
        assertThat(r.high()).isEqualTo(1);
        assertThat(r.medium()).isEqualTo(1);
        assertThat(r.low()).isEqualTo(1);
        assertThat(r.truncated()).isFalse();
        for (LanguageFlag f : r.flags()) {
            assertThat(r.text().substring(f.start(), f.end())).isEqualTo(f.matched());
        }
    }

    @Test
    void aHiddenCharacterMustNotHideTheWording() {
        LanguageCheckResponse r = service.check(7L, "Fe\u200Bmale\u200B only, age\u200B below 30.");

        assertThat(r.text()).isEqualTo("Female only, age below 30.");
        assertThat(r.flags()).extracting(LanguageFlag::rule).containsExactly("gender-only", "age-limit");
    }

    @Test
    void cleanTextShouldGiveNoFlagsAndZeroCounts() {
        LanguageCheckResponse r = service.check(7L, "A friendly team, attractive salary and a clear roadmap.");

        assertThat(r.flags()).isEmpty();
        assertThat(r.high() + r.medium() + r.low()).isZero();
    }

    @Test
    void textThatIsOnlyHiddenCharactersShouldBeRejectedNotCheckedAsEmpty() {
        assertThatThrownBy(() -> service.check(7L, "\u200B\u200B\u0007")).isInstanceOf(BadRequestException.class);
    }

    @Test
    void sixtyChecksAMinuteShouldWorkAndTheNextShouldBeRefused() {
        for (int i = 0; i < LanguageCheckService.PER_MINUTE; i++) {
            service.check(7L, "A clean sentence.");
        }

        assertThatThrownBy(() -> service.check(7L, "A clean sentence."))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
        assertThat(service.check(8L, "A clean sentence.").flags()).isEmpty();   // doosra user theek
    }
}