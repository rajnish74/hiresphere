package com.hiresphere.candidate.ai;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateAiSettingsServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-14T10:00:00Z");

    @Mock
    private CandidateAiSettingsRepository repository;

    private CandidateAiSettingsService service;

    @BeforeEach
    void setUp() {
        service = new CandidateAiSettingsService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void aCandidateWithoutARowShouldNotHaveAllowedAnything() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        assertThat(service.get(7L).allowAiReview()).isFalse();
        assertThat(service.allowsAiReview(7L)).isFalse();
    }

    @Test
    void shouldReportWhatWasSaved() {
        when(repository.findById(7L)).thenReturn(Optional.of(new CandidateAiSettings(7L, true, NOW)));
        when(repository.findById(8L)).thenReturn(Optional.of(new CandidateAiSettings(8L, false, NOW)));

        assertThat(service.allowsAiReview(7L)).isTrue();
        assertThat(service.allowsAiReview(8L)).isFalse();
        assertThat(service.get(7L).allowAiReview()).isTrue();
    }

    @Test
    void updatingShouldUpsertWithTheClocksTimeAndReturnTheNewValue() {
        assertThat(service.update(7L, true).allowAiReview()).isTrue();
        verify(repository).upsert(7L, true, NOW);

        assertThat(service.update(7L, false).allowAiReview()).isFalse();
        verify(repository).upsert(7L, false, NOW);
    }
}