package com.hiresphere.summary;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.entity.WorkMode;
import com.hiresphere.match.JobFacts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicantSummaryServiceTest {

    private static final JobFacts JOB = new JobFacts(10L, "Java Backend Developer", "Acme", "Pune", WorkMode.HYBRID, 3, 6,
            List.of("Java", "Spring Boot", "PostgreSQL"));
    private static final SummaryDraft DRAFT = new SummaryDraft("The candidate lists 1 of the 3 skills the job asks for.",
            List.of("Skills on the profile that the job lists: Java."),
            List.of("Skills the job lists that are not on the profile: Spring Boot and PostgreSQL."),
            List.of("The candidate says they like APIs."));

    @Mock
    private ApplicantSource source;
    @Mock
    private ApplicantSummaryGenerator generator;

    private ApplicantSummaryService service;

    @BeforeEach
    void setUp() {
        service = new ApplicantSummaryService(source, generator);
    }

    private ApplicantView view(String letter) {
        return new ApplicantView(JOB, new ApplicantFacts(Set.of("java"), 2, "Patna", List.of("Dev"), letter, true));
    }

    private void generatorReturns(ApplicantView view, SummaryDraft draft, ApplicantSummaryGenerator.Source src,
                                  String reason, boolean cached) {
        when(source.load(anyLong(), anyLong())).thenReturn(view);
        when(generator.generate(anyLong(), any(ApplicantView.class)))
                .thenReturn(new ApplicantSummaryGenerator.Generated(draft, src, reason, cached));
    }

    @Test
    void shouldReturnTheDraftWithItsSourceAndTheFlagsAndNoScoreOrRank() {
        generatorReturns(view("I like APIs."), DRAFT, ApplicantSummaryGenerator.Source.AI, null, false);

        ApplicantSummaryResponse r = service.summarise(7L, 100L);

        assertThat(r.applicationId()).isEqualTo(100L);
        assertThat(r.jobTitle()).isEqualTo("Java Backend Developer");
        assertThat(r.overview()).isEqualTo(DRAFT.overview());
        assertThat(r.matches()).isEqualTo(DRAFT.matches());
        assertThat(r.gaps()).isEqualTo(DRAFT.gaps());
        assertThat(r.coverLetter()).isEqualTo(DRAFT.coverLetter());
        assertThat(r.coverLetterProvided()).isTrue();
        assertThat(r.source()).isEqualTo("AI");
        assertThat(r.reason()).isNull();
        assertThat(r.degraded()).isFalse();
        assertThat(r.cached()).isFalse();
        assertThat(r.toString().toLowerCase()).doesNotContain("score", "rank", "fit", "recommend");
    }

    @Test
    void aSummaryBuiltWithoutTheAiBecauseTheCandidateDidNotAllowItIsNotAFailure() {
        generatorReturns(view("I like APIs."), new SummaryDraft(DRAFT.overview(), DRAFT.matches(), DRAFT.gaps(), List.of()),
                ApplicantSummaryGenerator.Source.TEMPLATE, ApplicantSummaryGenerator.NOT_ALLOWED, false);

        ApplicantSummaryResponse r = service.summarise(7L, 100L);

        assertThat(r.source()).isEqualTo("TEMPLATE");
        assertThat(r.reason()).isEqualTo("CANDIDATE_NOT_ALLOWED");
        assertThat(r.degraded()).isFalse();
        assertThat(r.coverLetter()).isEmpty();
    }

    @Test
    void noCoverLetterShouldBeReportedSoTheScreenCanSayThereIsNone() {
        generatorReturns(view(null), new SummaryDraft(DRAFT.overview(), DRAFT.matches(), DRAFT.gaps(), List.of()),
                ApplicantSummaryGenerator.Source.TEMPLATE, ApplicantSummaryGenerator.NO_LETTER, false);

        ApplicantSummaryResponse r = service.summarise(7L, 100L);

        assertThat(r.coverLetterProvided()).isFalse();
        assertThat(r.reason()).isEqualTo("NO_COVER_LETTER");
        assertThat(r.degraded()).isFalse();
    }

    @Test
    void anAiFailureShouldBeFlaggedAsDegradedWithItsReason() {
        generatorReturns(view("I like APIs."), DRAFT, ApplicantSummaryGenerator.Source.TEMPLATE, "TIMEOUT", false);

        ApplicantSummaryResponse r = service.summarise(7L, 100L);

        assertThat(r.degraded()).isTrue();
        assertThat(r.reason()).isEqualTo("TIMEOUT");
    }

    @Test
    void aCachedAnswerShouldBeMarkedCached() {
        generatorReturns(view("I like APIs."), DRAFT, ApplicantSummaryGenerator.Source.AI, null, true);

        assertThat(service.summarise(7L, 100L).cached()).isTrue();
    }

    @Test
    void theAiShouldBeBilledToTheRecruiterWhoAsked() {
        generatorReturns(view("I like APIs."), DRAFT, ApplicantSummaryGenerator.Source.AI, null, false);

        service.summarise(7L, 100L);

        verify(generator).generate(eq(7L), any(ApplicantView.class));
    }

    @Test
    void anApplicationThatIsNotTheRecruitersShouldStopEverythingBeforeTheGenerator() {
        when(source.load(7L, 100L)).thenThrow(new ResourceNotFoundException("Application not found"));

        assertThatThrownBy(() -> service.summarise(7L, 100L)).isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(generator);
    }

    @Test
    void tenRequestsAMinuteShouldWorkAndTheNextShouldBeRefusedBeforeAnythingIsRead() {
        generatorReturns(view("I like APIs."), DRAFT, ApplicantSummaryGenerator.Source.AI, null, true);
        for (int i = 0; i < ApplicantSummaryService.PER_MINUTE; i++) {
            service.summarise(7L, 100L);
        }

        assertThatThrownBy(() -> service.summarise(7L, 100L))
                .isInstanceOfSatisfying(AppException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));

        verify(source, org.mockito.Mockito.times(ApplicantSummaryService.PER_MINUTE)).load(anyLong(), anyLong());
        verify(generator, never()).generate(eq(7L), eq(null));
    }

    @Test
    void theLimitShouldBePerRecruiter() {
        generatorReturns(view("I like APIs."), DRAFT, ApplicantSummaryGenerator.Source.AI, null, true);
        for (int i = 0; i < ApplicantSummaryService.PER_MINUTE; i++) {
            service.summarise(7L, 100L);
        }

        assertThat(service.summarise(8L, 100L).overview()).isNotBlank();
    }
}