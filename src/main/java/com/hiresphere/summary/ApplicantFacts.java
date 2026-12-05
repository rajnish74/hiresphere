package com.hiresphere.summary;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;


public record ApplicantFacts(Set<String> skillKeys, Integer experienceYears, String location,
                             List<String> pastRoleTitles, String coverLetter, boolean aiAllowed) {

    public static final int MAX_ROLES = 5;

    public ApplicantFacts {
        skillKeys = skillKeys == null ? Set.of()
                : Set.copyOf(skillKeys.stream().filter(Objects::nonNull).collect(Collectors.toSet()));
        pastRoleTitles = pastRoleTitles == null ? List.of()
                : pastRoleTitles.stream().filter(Objects::nonNull).limit(MAX_ROLES).toList();
        coverLetter = coverLetter == null ? "" : coverLetter;
    }

    public boolean hasCoverLetter() {
        return !coverLetter.isBlank();
    }
}