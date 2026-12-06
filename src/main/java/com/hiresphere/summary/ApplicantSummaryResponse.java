package com.hiresphere.summary;

import java.util.List;


public record ApplicantSummaryResponse(Long applicationId, String jobTitle, String overview, List<String> matches,
                                       List<String> gaps, List<String> coverLetter, boolean coverLetterProvided,
                                       String source, String reason, boolean degraded, boolean cached) {

    static ApplicantSummaryResponse of(Long applicationId, ApplicantView view,
                                       ApplicantSummaryGenerator.Generated generated) {
        SummaryDraft d = generated.draft();
        return new ApplicantSummaryResponse(applicationId, view.job().title(), d.overview(), d.matches(), d.gaps(),
                d.coverLetter(), view.applicant().hasCoverLetter(), generated.source().name(), generated.reason(),
                generated.degraded(), generated.cached());
    }
}