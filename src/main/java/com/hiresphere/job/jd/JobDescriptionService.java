package com.hiresphere.job.jd;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.util.FixedWindowLimiter;
import com.hiresphere.job.language.InclusiveLanguageChecker;
import com.hiresphere.job.language.LanguageFlag;
import com.hiresphere.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobDescriptionService {

    static final int PER_MINUTE = 10;

    private final JobDescriptionGenerator generator;
    private final UserService userService;

    private final FixedWindowLimiter limiter = new FixedWindowLimiter(PER_MINUTE, Duration.ofMinutes(1));

    public JobDescriptionResponse generate(Long userId, JdBrief brief) {
        if (!limiter.tryAcquire("user:" + userId)) {
            throw new AppException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please slow down.");
        }
        if (!userService.getById(userId).emailVerified()) {
            throw new AppException(HttpStatus.FORBIDDEN, "Please verify your email address before using the AI tools");
        }
        if (brief.title().isEmpty()) {
            throw new BadRequestException("Please enter a job title");
        }
        refuseExcludingWording(brief);

        JobDescriptionGenerator.Generated generated = generator.generate(userId, brief);
        JdDraft draft = generated.draft();
        String description = JdText.assemble(draft);

        InclusiveLanguageChecker.Report report = InclusiveLanguageChecker.check(description);
        boolean template = generated.source() == JobDescriptionGenerator.Source.TEMPLATE;
        return new JobDescriptionResponse(description,
                new JobDescriptionResponse.Sections(draft.about(), draft.responsibilities(), draft.requirements(),
                        draft.niceToHave()),
                generated.source().name(), template, generated.degradedReason(), generated.cached(),
                new JobDescriptionResponse.Language((int) report.count(LanguageFlag.Severity.HIGH),
                        (int) report.count(LanguageFlag.Severity.MEDIUM), (int) report.count(LanguageFlag.Severity.LOW),
                        report.truncated(), report.flags()));
    }

    private void refuseExcludingWording(JdBrief brief) {
        List<String> parts = new ArrayList<>();
        parts.add(brief.title());
        if (brief.location() != null) {
            parts.add(brief.location());
        }
        parts.addAll(brief.skills());
        parts.addAll(brief.highlights());

        List<String> high = InclusiveLanguageChecker.check(String.join("\n", parts)).flags().stream()
                .filter(f -> f.severity() == LanguageFlag.Severity.HIGH)
                .map(LanguageFlag::matched).distinct().limit(3).map(m -> "\"" + m + "\"")
                .collect(Collectors.toList());
        if (!high.isEmpty()) {
            throw new BadRequestException("Your points contain wording that can exclude people: "
                    + String.join(", ", high) + ". Please rewrite it and try again.");
        }
    }
}