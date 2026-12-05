package com.hiresphere.job.jd;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.job.entity.WorkMode;
import com.hiresphere.job.jd.*;
import com.hiresphere.user.dto.UserResponse;
import com.hiresphere.user.entity.Role;
import com.hiresphere.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JobDescriptionServiceTest {

    private static final JdDraft DRAFT = new JdDraft("You will build services for a hiring platform.",
            List.of("Build APIs with Java.", "Review code with the team.", "Write tests for the services."),
            List.of("Experience with Java.", "Good testing habits.", "Clear writing."), List.of());

    @Mock
    private JobDescriptionGenerator generator;

    @Mock
    private UserService userService;

    private JobDescriptionService service;

    @BeforeEach
    void setUp() {
        service = new JobDescriptionService(generator, userService);
    }

    private JdBrief brief(String title, List<String> highlights) {
        return new JdBrief(title, JdLevel.MID, List.of("Java"), 3, WorkMode.HYBRID, "Pune", highlights);
    }

    private void verifiedRecruiter(Long id) {
        when(userService.getById(id)).thenReturn(new UserResponse(id, "Maya", "maya@test.com", Role.RECRUITER, true));
    }

    private void generatorReturns(JdDraft draft, JobDescriptionGenerator.Source source, String reason, boolean cached) {
        when(generator.generate(any(Long.class), any(JdBrief.class)))
                .thenReturn(new JobDescriptionGenerator.Generated(draft, source, reason, cached));
    }

    @Test
    void shouldAssembleTheDescriptionAndCarryTheSectionsAndTheLanguageReport() {
        verifiedRecruiter(7L);
        generatorReturns(DRAFT, JobDescriptionGenerator.Source.AI, null, false);

        JobDescriptionResponse r = service.generate(7L, brief("Java Developer", List.of("Build APIs")));

        assertThat(r.description()).isEqualTo(JdText.assemble(DRAFT));
        assertThat(r.sections().about()).isEqualTo(DRAFT.about());
        assertThat(r.sections().responsibilities()).isEqualTo(DRAFT.responsibilities());
        assertThat(r.source()).isEqualTo("AI");
        assertThat(r.degraded()).isFalse();
        assertThat(r.degradedReason()).isNull();
        assertThat(r.cached()).isFalse();
        assertThat(r.language().flags()).isEmpty();
        assertThat(r.language().high() + r.language().medium() + r.language().low()).isZero();
    }

    @Test
    void theOutlineShouldBeFlaggedAsDegradedWithItsReason() {
        verifiedRecruiter(7L);
        generatorReturns(DRAFT, JobDescriptionGenerator.Source.TEMPLATE, "TIMEOUT", false);

        JobDescriptionResponse r = service.generate(7L, brief("Java Developer", null));

        assertThat(r.source()).isEqualTo("TEMPLATE");
        assertThat(r.degraded()).isTrue();
        assertThat(r.degradedReason()).isEqualTo("TIMEOUT");
    }

    @Test
    void aCachedAnswerShouldBeMarkedCached() {
        verifiedRecruiter(7L);
        generatorReturns(DRAFT, JobDescriptionGenerator.Source.AI, null, true);

        assertThat(service.generate(7L, brief("Java Developer", null)).cached()).isTrue();
    }

    @Test
    void theLanguageReportShouldPointExactlyIntoTheReturnedDescription() {
        verifiedRecruiter(7L);
        JdDraft withRockstar = new JdDraft("You will be a rockstar on our team.", DRAFT.responsibilities(),
                DRAFT.requirements(), List.of());
        generatorReturns(withRockstar, JobDescriptionGenerator.Source.AI, null, false);

        JobDescriptionResponse r = service.generate(7L, brief("Java Developer", null));

        assertThat(r.language().low()).isEqualTo(1);
        assertThat(r.language().flags()).hasSize(1);
        assertThat(r.language().flags().get(0).rule()).isEqualTo("coded-title");
        var flag = r.language().flags().get(0);
        assertThat(r.description().substring(flag.start(), flag.end())).isEqualTo(flag.matched());
    }

    @Test
    void aRecruiterWithAnUnverifiedEmailShouldBeRefusedBeforeAnythingElse() {
        when(userService.getById(7L)).thenReturn(new UserResponse(7L, "Maya", "maya@test.com", Role.RECRUITER, false));

        assertThatThrownBy(() -> service.generate(7L, brief("Java Developer", null)))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        verifyNoInteractions(generator);
    }

    @Test
    void aBlankTitleShouldBeABadRequestAndCostNothing() {
        verifiedRecruiter(7L);

        assertThatThrownBy(() -> service.generate(7L, brief("\u200B  ", null))).isInstanceOf(BadRequestException.class);

        verifyNoInteractions(generator);
    }

    @Test
    void directlyExcludingWordingInTheBriefShouldBeSentBackAndNeverReachTheAi() {
        verifiedRecruiter(7L);

        assertThatThrownBy(() -> service.generate(7L, brief("Java Developer", List.of("Male candidates only"))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("\"Male candidates only\"")
                .hasMessageContaining("rewrite");

        assertThatThrownBy(() -> service.generate(7L, brief("Salesman, age below 30", null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("age below");

        verifyNoInteractions(generator);
    }

    @Test
    void milderWordingInTheBriefShouldStillGoToTheGeneratorWhoseValidatorWillCatchIt() {
        verifiedRecruiter(7L);
        generatorReturns(DRAFT, JobDescriptionGenerator.Source.AI, null, false);

        service.generate(7L, brief("Java Developer", List.of("Young and energetic team")));

        verify(generator).generate(eq(7L), any(JdBrief.class));
    }

    @Test
    void tenRequestsAMinuteShouldWorkAndTheNextShouldBeRefusedBeforeAnythingIsRead() {
        verifiedRecruiter(7L);
        generatorReturns(DRAFT, JobDescriptionGenerator.Source.AI, null, true);

        for (int i = 0; i < JobDescriptionService.PER_MINUTE; i++) {
            service.generate(7L, brief("Java Developer", null));
        }

        assertThatThrownBy(() -> service.generate(7L, brief("Java Developer", null)))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));

        verify(userService, times(JobDescriptionService.PER_MINUTE)).getById(7L);
    }

    @Test
    void theLimitShouldBePerUser() {
        verifiedRecruiter(7L);
        verifiedRecruiter(8L);
        generatorReturns(DRAFT, JobDescriptionGenerator.Source.AI, null, true);

        for (int i = 0; i < JobDescriptionService.PER_MINUTE; i++) {
            service.generate(7L, brief("Java Developer", null));
        }

        assertThat(service.generate(8L, brief("Java Developer", null)).description()).isNotBlank();
    }
}
