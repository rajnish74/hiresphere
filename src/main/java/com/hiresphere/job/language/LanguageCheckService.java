package com.hiresphere.job.language;

import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.util.FixedWindowLimiter;
import com.hiresphere.job.language.LanguageFlag.Severity;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class LanguageCheckService {

    static final int MAX_CHARS = 10_000;
    static final int PER_MINUTE = 60;

    private final FixedWindowLimiter limiter = new FixedWindowLimiter(PER_MINUTE, Duration.ofMinutes(1));

    public LanguageCheckResponse check(Long userId, String raw) {
        if (!limiter.tryAcquire("user:" + userId)) {
            throw new AppException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please slow down.");
        }
        String text = UntrustedText.clean(raw, MAX_CHARS).text();
        if (text.isBlank()) {
            throw new BadRequestException("There is no text to check");
        }
        InclusiveLanguageChecker.Report report = InclusiveLanguageChecker.check(text);
        return new LanguageCheckResponse(text, report.flags(), (int) report.count(Severity.HIGH),
                (int) report.count(Severity.MEDIUM), (int) report.count(Severity.LOW), report.truncated());
    }
}