package com.hiresphere.outreach.service;

import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.outreach.dto.CreateOutreachSequenceRequest.StepInput;
import com.hiresphere.outreach.dto.OutreachAiDraftDto;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OutreachAiService {

    private static final String FEATURE = "OUTREACH_SEQUENCE_DRAFT";
    private static final String SYSTEM_PROMPT = """
            You are an expert technical recruiting sourcer writing concise, human, high-reply 3-step email outreach sequences.
            Use these exact merge placeholders where natural: {{candidateName}}, {{companyName}}, {{jobTitle}}.
            Keep each email short (under 90 words), respectful, and zero hype.
            """;

    private static final Map<String, Object> SCHEMA = buildSchema();

    private final StructuredAi structuredAi;
    private final CompanyRepository companyRepository;

    public OutreachAiDraftDto draftSequence(Long recruiterUserId, String jobTitle, String pitchNotes) {
        String companyName = companyRepository.findByOwnerId(recruiterUserId)
                .map(Company::getName)
                .orElse("our engineering team");

        UntrustedText.Wrapped notes = UntrustedText.wrap("PITCH", pitchNotes == null ? "" : pitchNotes, 500);
        String userPrompt = """
                Company: %s
                Target Role: %s
                Extra Context:
                %s

                Generate a 3-step outreach sequence (Day 0 intro, Day 3 follow-up, Day 7 polite closing note).
                """.formatted(companyName, jobTitle, notes.block());

        try {
            AiDraftPayload res = AiCallContext.with(
                    FEATURE,
                    recruiterUserId,
                    () -> structuredAi.ask(SYSTEM_PROMPT, userPrompt, SCHEMA, AiDraftPayload.class).value()
            );
            if (res == null || res.steps() == null || res.steps().isEmpty()) {
                throw new AiException(AiException.Kind.INVALID_OUTPUT, "Empty outreach draft");
            }
            List<StepInput> steps = res.steps().stream()
                    .limit(4)
                    .map(s -> new StepInput(
                            Math.max(0, Math.min(30, s.delayDays() == null ? 0 : s.delayDays())),
                            s.subjectTemplate() == null ? "Opportunity: {{jobTitle}} at {{companyName}}" : s.subjectTemplate().trim(),
                            s.bodyTemplate() == null ? "" : s.bodyTemplate().trim()
                    ))
                    .toList();
            return new OutreachAiDraftDto(
                    res.suggestedName() == null || res.suggestedName().isBlank()
                            ? jobTitle + " — Sourcing Sequence"
                            : res.suggestedName().trim(),
                    steps,
                    "AI"
            );
        } catch (AiException ex) {
            log.warn("Outreach AI draft fell back: {}", ex.getKind());
            return fallbackDraft(jobTitle);
        }
    }

    private OutreachAiDraftDto fallbackDraft(String jobTitle) {
        List<StepInput> steps = List.of(
                new StepInput(
                        0,
                        "{{jobTitle}} at {{companyName}} — quick intro",
                        "Hi {{candidateName}},\n\nI came across your profile and was impressed by your engineering work. We're hiring for a {{jobTitle}} role at {{companyName}} with high ownership and transparent compensation.\n\nWould you be open to a quick 15-minute chat this week?\n\nBest,\nHiring Team"
                ),
                new StepInput(
                        3,
                        "Re: {{jobTitle}} at {{companyName}}",
                        "Hi {{candidateName}},\n\nJust floating this back to the top of your inbox in case last week was busy. Happy to share the role scope, tech stack, and salary band upfront if you're curious.\n\nLet me know if you'd like to connect!"
                ),
                new StepInput(
                        4,
                        "Closing the loop — {{jobTitle}}",
                        "Hi {{candidateName}},\n\nI'll keep this brief — I won't clutter your inbox further, but if the timing isn't right today, feel free to reach out anytime when you explore your next move.\n\nWishing you a great week ahead!"
                )
        );
        return new OutreachAiDraftDto(jobTitle + " — 3-Step Sourcing", steps, "FALLBACK");
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Map<String, Object>> stepProps = new LinkedHashMap<>();
        stepProps.put("delayDays", JsonSchemas.integer("Days to wait after previous step (0 for step 1, e.g. 3 and 4 for follow-ups)"));
        stepProps.put("subjectTemplate", JsonSchemas.string("Short email subject with optional {{jobTitle}} or {{companyName}}"));
        stepProps.put("bodyTemplate", JsonSchemas.string("Concise email body using {{candidateName}}, {{companyName}}, {{jobTitle}}"));

        Map<String, Map<String, Object>> root = new LinkedHashMap<>();
        root.put("suggestedName", JsonSchemas.string("Short campaign title"));
        root.put("steps", JsonSchemas.array(JsonSchemas.object(stepProps), 3));
        return JsonSchemas.object(root);
    }

    private record AiStep(Integer delayDays, String subjectTemplate, String bodyTemplate) {
    }

    private record AiDraftPayload(String suggestedName, List<AiStep> steps) {
    }
}