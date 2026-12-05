package com.hiresphere.job.jd;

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
import com.hiresphere.ai.usage.AiUsageStore;
import com.hiresphere.ai.usage.UsageEntry;
import com.hiresphere.ai.usage.UsageLog;
import com.hiresphere.ai.usage.UsageStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;


@Slf4j
@Service
public class JobDescriptionGenerator {

    public static final String FEATURE = "JD_GENERATE";

    private static final Map<String, Object> SCHEMA = JsonSchemas.object(Map.of(
            "about", JsonSchemas.string("Two to four sentences about the role"),
            "responsibilities", JsonSchemas.array(JsonSchemas.string("One sentence about the day-to-day work"), 8),
            "requirements", JsonSchemas.array(JsonSchemas.string("One sentence about what the person must have"), 8),
            "niceToHave", JsonSchemas.array(JsonSchemas.string("One sentence about something that helps"), 5)));

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Answer(String about, List<String> responsibilities, List<String> requirements,
                         List<String> niceToHave) {
    }

    public enum Source { AI, TEMPLATE }

    public record Generated(JdDraft draft, Source source, String degradedReason, boolean cached) {
    }

    private final StructuredAi ai;
    private final AiResultCache cache;
    private final AiUsageStore usage;
    private final AiMetrics metrics;
    private final JdValidator validator;

    public JobDescriptionGenerator(StructuredAi ai, AiResultCache cache, AiUsageStore usage, AiMetrics metrics,
                                   JdValidator validator) {
        this.ai = ai;
        this.cache = cache;
        this.usage = usage;
        this.metrics = metrics;
        this.validator = validator;
    }

    public Generated generate(Long userId, JdBrief brief) {
        String sheet = JdFactSheet.build(brief);
        return AiCallContext.with(FEATURE, userId, () -> viaAi(brief, sheet));
    }

    private Generated viaAi(JdBrief brief, String sheet) {
        String system = PromptTemplate.load("jd-generate.system").render(Map.of());
        PromptTemplate userTemplate = PromptTemplate.load("jd-generate.user");
        UntrustedText.Wrapped wrapped = UntrustedText.wrap("BRIEF", sheet, 4000);

        String key = AiResultCache.keyOf("jd-generate", system,
                userTemplate.render(Map.of("brief", wrapped.text())), SCHEMA.toString());
        try {
            AiResultCache.Lookup<JdDraft> lookup = cache.get(key, () -> ask(system, userTemplate, wrapped));
            if (lookup.hit()) {
                AiCallContext.Context context = AiCallContext.current();
                UsageLog.quietly(usage, new UsageEntry(context.userId(), context.feature(), null, UsageStatus.CACHED,
                        null, 0, 0, 0, 0));
                metrics.cached(context.feature());
            }
            return new Generated(lookup.value(), Source.AI, null, lookup.hit());
        } catch (AiException e) {
            log.warn("Job description fell back to the outline: {}", e.getKind());
            return new Generated(JdTemplate.build(brief), Source.TEMPLATE, e.getKind().name(), false);
        }
    }

    private JdDraft ask(String system, PromptTemplate userTemplate, UntrustedText.Wrapped brief) {
        String prompt = userTemplate.render(Map.of("brief", brief.block()));
        Answer answer = ai.ask(system, prompt, SCHEMA, Answer.class).value();

        JdValidator.Outcome outcome = validator.validate(answer.about(), answer.responsibilities(),
                answer.requirements(), answer.niceToHave(), brief.text());
        if (!outcome.ok()) {
            log.warn("Job description rejected: {}", outcome.problem());
            throw new AiException(Kind.INVALID_OUTPUT, "job description rejected: " + outcome.problem());
        }
        return outcome.draft();
    }
}