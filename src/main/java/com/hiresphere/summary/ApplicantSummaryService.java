package com.hiresphere.summary;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.util.FixedWindowLimiter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class ApplicantSummaryService {

    static final int PER_MINUTE = 10;

    private final ApplicantSource source;
    private final ApplicantSummaryGenerator generator;

    private final FixedWindowLimiter limiter = new FixedWindowLimiter(PER_MINUTE, Duration.ofMinutes(1));

    public ApplicantSummaryResponse summarise(Long recruiterId, Long applicationId) {
        if (!limiter.tryAcquire("user:" + recruiterId)) {
            throw new AppException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please slow down.");
        }
        ApplicantView view = source.load(recruiterId, applicationId);   // 403 ya 404 ya 409
        return ApplicantSummaryResponse.of(applicationId, view, generator.generate(recruiterId, view));
    }
}