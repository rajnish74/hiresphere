package com.hiresphere.job.language;

public record LanguageFlag(String rule, Category category, Severity severity, String matched, int start, int end,
                           String message, String suggestion) {

    public enum Severity {
        HIGH,
        MEDIUM,
        LOW
    }

    public enum Category {
        GENDER,
        AGE,
        MARITAL_STATUS,
        APPEARANCE,
        RELIGION_CASTE,
        DISABILITY,
        LANGUAGE_ORIGIN,
        CULTURE_FIT,
        TONE
    }
}