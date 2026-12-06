package com.hiresphere.summary;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.AiException.Kind;
import com.hiresphere.ai.cache.AiResultCache;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.metrics.AiMetrics;
import com.hiresphere.ai.prompt.PromptTemplate;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.ai.resume.PiiRedactor;
import com.hiresphere.ai.usage.AiUsageStore;
import com.hiresphere.ai.usage.UsageEntry;
import com.hiresphere.ai.usage.UsageLog;
import com.hiresphere.ai.usage.UsageStatus;
import com.hiresphere.match.JobFacts;
import com.hiresphere.match.MatchBreakdown;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * Saar banata hai. AI tabhi jab candidate ne ijazat di ho aur cover letter ho; warna (ya AI fail ho, ya text jaanch
 * mein fail ho) code ka bana saar. Dhyan: is class par @Transactional nahi, AI call lambi chal sakti hai.
 */
@Slf4j
@Service
public class ApplicantSummaryGenerator {

    public static final String FEATURE = "APPLICANT_SUMMARY";
    /** Jaan-boojhkar hain, kharabi nahi: degraded nahi ginte. */
    public static final String NOT_ALLOWED = "CANDIDATE_NOT_ALLOWED";
    public static final String NO_LETTER = "NO_COVER_LETTER";

    static final int MAX_LETTER_CHARS = 1_500;
    static final int MIN_LETTER_CHARS = 80;
    private static final int MAX_RAW_LETTER = 20_000;   // redaction ke regex ko bounded input

    private static final Map<String, Object> SCHEMA = JsonSchemas.object(Map.of(
            "overview", JsonSchemas.string("One or two neutral sentences about what the application contains"),
            "matches", JsonSchemas.array(JsonSchemas.string("One sentence about what matches the job"), 3),
            "gaps", JsonSchemas.array(JsonSchemas.string("One sentence about what is not on the profile"), 3),
            "coverLetter", JsonSchemas.array(JsonSchemas.string("One sentence about what the cover letter says"), 2)));

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Answer(String overview, List<String> matches, List<String> gaps, List<String> coverLetter) {
    }

    public enum Source { AI, TEMPLATE }

    /** reason: null (AI ne likha), NOT_ALLOWED, NO_LETTER, ya AiException.Kind ka naam (AI chahiye tha, mila nahi). */
    public record Generated(SummaryDraft draft, Source source, String reason, boolean cached) {

        public boolean degraded() {
            return source == Source.TEMPLATE && reason != null && !NOT_ALLOWED.equals(reason) && !NO_LETTER.equals(reason);
        }
    }

    private final StructuredAi ai;
    private final AiResultCache cache;
    private final AiUsageStore usage;
    private final AiMetrics metrics;
    private final SummaryValidator validator;

    public ApplicantSummaryGenerator(StructuredAi ai, AiResultCache cache, AiUsageStore usage, AiMetrics metrics,
                                     SummaryValidator validator) {
        this.ai = ai;
        this.cache = cache;
        this.usage = usage;
        this.metrics = metrics;
        this.validator = validator;
    }

    public Generated generate(Long recruiterId, ApplicantView view) {
        JobFacts job = view.job();
        ApplicantFacts applicant = view.applicant();
        MatchBreakdown breakdown = ApplicantMatch.breakdown(job, applicant);
        SummaryDraft fallback = ApplicantTemplate.build(breakdown);


        if (!applicant.aiAllowed()) {
            return new Generated(fallback, Source.TEMPLATE, NOT_ALLOWED, false);
        }
        String rawLetter = applicant.coverLetter();
        if (rawLetter.length() > MAX_RAW_LETTER) {
            rawLetter = rawLetter.substring(0, MAX_RAW_LETTER);
        }
        UntrustedText.Wrapped letter = UntrustedText.wrap("LETTER", PiiRedactor.redact(rawLetter).text(), MAX_LETTER_CHARS);
        if (letter.text().strip().length() < MIN_LETTER_CHARS) {
            return new Generated(fallback, Source.TEMPLATE, NO_LETTER, false);
        }
        String sheet = ApplicantFactSheet.build(breakdown, applicant, job.title());
        UntrustedText.Wrapped facts = UntrustedText.wrap("FACTS", sheet, 4000);
        return AiCallContext.with(FEATURE, recruiterId, () -> viaAi(fallback, facts, letter));
    }

    private Generated viaAi(SummaryDraft fallback, UntrustedText.Wrapped facts, UntrustedText.Wrapped letter) {
        String system = PromptTemplate.load("applicant-summary.system").render(Map.of());
        PromptTemplate userTemplate = PromptTemplate.load("applicant-summary.user");
        // Key mein random boundary nahi (wo har baar alag hai), sirf saaf text
        String key = AiResultCache.keyOf("applicant-summary", system,
                userTemplate.render(Map.of("facts", facts.text(), "coverLetter", letter.text())), SCHEMA.toString());
        try {
            AiResultCache.Lookup<SummaryDraft> lookup = cache.get(key, () -> ask(system, userTemplate, facts, letter));
            if (lookup.hit()) {
                AiCallContext.Context context = AiCallContext.current();
                UsageLog.quietly(usage, new UsageEntry(context.userId(), context.feature(), null, UsageStatus.CACHED,
                        null, 0, 0, 0, 0));
                metrics.cached(context.feature());
            }
            return new Generated(lookup.value(), Source.AI, null, lookup.hit());
        } catch (AiException e) {
            log.warn("Applicant summary fell back to the template: {}", e.getKind());
            return new Generated(fallback, Source.TEMPLATE, e.getKind().name(), false);
        }
    }

    private SummaryDraft ask(String system, PromptTemplate userTemplate, UntrustedText.Wrapped facts,
                             UntrustedText.Wrapped letter) {
        String prompt = userTemplate.render(Map.of("facts", facts.block(), "coverLetter", letter.block()));
        Answer answer = ai.ask(system, prompt, SCHEMA, Answer.class).value();

        SummaryValidator.Outcome outcome = validator.validate(answer.overview(), answer.matches(), answer.gaps(),
                answer.coverLetter(), facts.text(), letter.text());
        if (!outcome.ok()) {
            log.warn("Applicant summary rejected: {}", outcome.problem());
            throw new AiException(Kind.INVALID_OUTPUT, "summary rejected: " + outcome.problem());
        }
        return outcome.draft();
    }
}