package com.hiresphere.job.language;

import java.util.List;

public record LanguageCheckResponse(String text, List<LanguageFlag> flags, int high, int medium, int low,
                                    boolean truncated) {
}