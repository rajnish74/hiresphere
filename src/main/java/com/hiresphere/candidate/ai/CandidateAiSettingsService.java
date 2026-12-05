package com.hiresphere.candidate.ai;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
public class CandidateAiSettingsService implements AiReviewConsent {

    public record Settings(boolean allowAiReview) {
    }

    private final CandidateAiSettingsRepository repository;
    private final Clock clock;

    @Autowired
    public CandidateAiSettingsService(CandidateAiSettingsRepository repository) {
        this(repository, Clock.systemUTC());
    }

    public CandidateAiSettingsService(CandidateAiSettingsRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Settings get(Long userId) {
        return new Settings(allowsAiReview(userId));
    }

    @Transactional
    public Settings update(Long userId, boolean allow) {
        repository.upsert(userId, allow, clock.instant());
        return new Settings(allow);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean allowsAiReview(Long userId) {
        return repository.findById(userId).map(CandidateAiSettings::isAllowAiReview).orElse(false);
    }
}