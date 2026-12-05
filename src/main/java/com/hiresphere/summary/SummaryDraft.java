package com.hiresphere.summary;

import java.util.List;

public record SummaryDraft(String overview, List<String> matches, List<String> gaps, List<String> coverLetter) {

    public SummaryDraft {
        overview = overview == null ? "" : overview;
        matches = matches == null ? List.of() : List.copyOf(matches);
        gaps = gaps == null ? List.of() : List.copyOf(gaps);
        coverLetter = coverLetter == null ? List.of() : List.copyOf(coverLetter);
    }
}