package com.hiresphere.onboarding.dto;

import java.time.Instant;
import java.time.LocalDate;

public record HiredCandidateOnboardingRowDto(
        Long applicationId,
        Long candidateUserId,
        String candidateName,
        String jobTitle,
        Instant hiredAt,
        LocalDate offerJoiningDate,
        OnboardingPlanDto plan
) {
}