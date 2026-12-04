package com.hiresphere.job.language;

import com.hiresphere.job.language.LanguageFlag.Category;
import com.hiresphere.job.language.LanguageFlag.Severity;

import java.util.regex.Pattern;

record LanguageRule(String id, Category category, Severity severity, Pattern pattern, String message,
                    String suggestion) {

    static LanguageRule of(String id, Category category, Severity severity, String regex, String message,
                           String suggestion) {
        return new LanguageRule(id, category, severity,
                Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE), message, suggestion);
    }
}