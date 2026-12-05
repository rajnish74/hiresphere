package com.hiresphere.interview.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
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
import com.hiresphere.application.dto.ApplicationDetailResponse;
import com.hiresphere.application.dto.RecruiterApplicationResponse;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.service.JobApplicationService;
import com.hiresphere.candidate.dto.CandidateProfileView;
import com.hiresphere.candidate.service.CandidateProfileService;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.interview.dto.InterviewKitResponse;
import com.hiresphere.interview.dto.InterviewKitResponse.InterviewQuestion;
import com.hiresphere.interview.dto.InterviewPrepResponse;
import com.hiresphere.interview.dto.InterviewPrepResponse.PracticeQuestion;
import com.hiresphere.job.service.JobQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewKitService {

    public static final String FEATURE_RECRUITER_KIT = "INTERVIEW_KIT";
    public static final String FEATURE_CANDIDATE_PREP = "INTERVIEW_PREP";

    private static final Set<ApplicationStatus> PREP_ELIGIBLE_STATUSES = Set.of(
            ApplicationStatus.SHORTLISTED,
            ApplicationStatus.INTERVIEW
    );

    private static final Map<String, Object> RECRUITER_SCHEMA = buildRecruiterSchema();
    private static final Map<String, Object> CANDIDATE_SCHEMA = buildCandidateSchema();

    private final JobApplicationService applicationService;
    private final JobQueryService jobQueryService;
    private final CandidateProfileService candidateProfileService;
    private final StructuredAi ai;
    private final AiResultCache cache;
    private final AiUsageStore usage;
    private final AiMetrics metrics;

    public InterviewKitResponse generateRecruiterKit(Long recruiterId, Long applicationId) {
        RecruiterApplicationResponse app = applicationService.getForRecruiter(recruiterId, applicationId);
        SkillGap gap = computeSkillGap(app.jobId(), app.candidateUserId());
        BackgroundContext bg = loadBackground(app.candidateUserId(), app.candidateHeadline());

        String factSheet = buildFactSheet(app.jobTitle(), null, bg, gap);
        return AiCallContext.with(FEATURE_RECRUITER_KIT, recruiterId,
                () -> callRecruiterAi(app.id(), app.jobTitle(), gap, factSheet));
    }

    public InterviewPrepResponse generateCandidatePrep(Long candidateId, Long applicationId) {
        ApplicationDetailResponse app = applicationService.getMine(candidateId, applicationId);
        if (!PREP_ELIGIBLE_STATUSES.contains(app.status())) {
            throw new BadRequestException(
                    "Interview prep unlocks once your application is shortlisted or in the interview stage.");
        }
        SkillGap gap = computeSkillGap(app.jobId(), candidateId);
        BackgroundContext bg = loadBackground(candidateId, null);

        String factSheet = buildFactSheet(app.jobTitle(), app.companyName(), bg, gap);
        return AiCallContext.with(FEATURE_CANDIDATE_PREP, candidateId,
                () -> callCandidateAi(app.id(), app.jobTitle(), app.companyName(), gap, factSheet));
    }

    private BackgroundContext loadBackground(Long candidateUserId, String fallbackHeadline) {
        Optional<CandidateProfileView> view = candidateProfileService.findView(candidateUserId, "");
        String headline = view.map(CandidateProfileView::headline)
                .filter(h -> !h.isBlank())
                .orElse(fallbackHeadline);
        int expCount = view.map(v -> v.experience() == null ? 0 : v.experience().size()).orElse(0);
        String level = expCount == 0
                ? "Entry-level / Fresher (no prior listed roles)"
                : expCount <= 2
                ? "Early-to-mid level (" + expCount + " listed role(s))"
                : "Experienced (" + expCount + " listed roles)";
        return new BackgroundContext(trimCap(headline, 120), level);
    }

    private InterviewKitResponse callRecruiterAi(Long applicationId, String jobTitle, SkillGap gap, String factSheet) {
        String system = PromptTemplate.load("interview-kit-recruiter.system").render(Map.of());
        PromptTemplate userTemplate = PromptTemplate.load("interview-kit-recruiter.user");
        UntrustedText.Wrapped facts = UntrustedText.wrap("FACTS", factSheet, 3000);
        String key = AiResultCache.keyOf("interview-kit-recruiter", system,
                userTemplate.render(Map.of("facts", facts.text())), RECRUITER_SCHEMA.toString());

        try {
            AiResultCache.Lookup<RecruiterAnswer> lookup = cache.get(key, () -> {
                String prompt = userTemplate.render(Map.of("facts", facts.block()));
                RecruiterAnswer answer = ai.ask(system, prompt, RECRUITER_SCHEMA, RecruiterAnswer.class).value();
                if (answer == null || answer.questions() == null || answer.questions().isEmpty()) {
                    throw new AiException(AiException.Kind.INVALID_OUTPUT, "Empty interview kit returned");
                }
                return answer;
            });
            recordCacheHitIfNeeded(lookup.hit());
            RecruiterAnswer ans = lookup.value();
            return new InterviewKitResponse(
                    applicationId, jobTitle, gap.matched(), gap.missing(),
                    safeText(ans.focusSummary(), "Focus on verifying core stack depth and adaptability on missing skills."),
                    ans.questions(),
                    "AI", lookup.hit(), null
            );
        } catch (AiException e) {
            log.warn("Recruiter interview kit fell back to template: {}", e.getKind());
            return fallbackRecruiterKit(applicationId, jobTitle, gap, e.getKind().name());
        }
    }

    private InterviewPrepResponse callCandidateAi(Long applicationId, String jobTitle, String companyName,
                                                  SkillGap gap, String factSheet) {
        String system = PromptTemplate.load("interview-prep-candidate.system").render(Map.of());
        PromptTemplate userTemplate = PromptTemplate.load("interview-prep-candidate.user");
        UntrustedText.Wrapped facts = UntrustedText.wrap("FACTS", factSheet, 3000);
        String key = AiResultCache.keyOf("interview-prep-candidate", system,
                userTemplate.render(Map.of("facts", facts.text())), CANDIDATE_SCHEMA.toString());

        try {
            AiResultCache.Lookup<CandidateAnswer> lookup = cache.get(key, () -> {
                String prompt = userTemplate.render(Map.of("facts", facts.block()));
                CandidateAnswer answer = ai.ask(system, prompt, CANDIDATE_SCHEMA, CandidateAnswer.class).value();
                if (answer == null || answer.practiceQuestions() == null || answer.practiceQuestions().isEmpty()) {
                    throw new AiException(AiException.Kind.INVALID_OUTPUT, "Empty interview prep returned");
                }
                return answer;
            });
            recordCacheHitIfNeeded(lookup.hit());
            CandidateAnswer ans = lookup.value();
            return new InterviewPrepResponse(
                    applicationId, jobTitle, companyName, gap.matched(), gap.missing(),
                    safeText(ans.overview(), "Balance reinforcing your strongest matched skills with quick fundamentals on gap areas."),
                    ans.focusTopics() != null ? ans.focusTopics() : List.of(),
                    ans.practiceQuestions(),
                    safeText(ans.studyTip(), "Prepare two concrete project stories using the STAR method."),
                    "AI", lookup.hit(), null
            );
        } catch (AiException e) {
            log.warn("Candidate interview prep fell back to template: {}", e.getKind());
            return fallbackCandidatePrep(applicationId, jobTitle, companyName, gap, e.getKind().name());
        }
    }

    private void recordCacheHitIfNeeded(boolean hit) {
        if (hit) {
            AiCallContext.Context context = AiCallContext.current();
            UsageLog.quietly(usage, new UsageEntry(context.userId(), context.feature(), null,
                    UsageStatus.CACHED, null, 0, 0, 0, 0));
            metrics.cached(context.feature());
        }
    }

    private SkillGap computeSkillGap(Long jobId, Long candidateUserId) {
        Map<String, String> jobSkills = jobQueryService.jobSkillMap(jobId);
        Set<String> candidateKeys = candidateProfileService.findSkillKeys(candidateUserId);

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, String> entry : jobSkills.entrySet()) {
            if (candidateKeys.contains(entry.getKey())) {
                matched.add(entry.getValue());
            } else {
                missing.add(entry.getValue());
            }
        }
        return new SkillGap(List.copyOf(matched), List.copyOf(missing));
    }

    private String buildFactSheet(String jobTitle, String companyName, BackgroundContext bg, SkillGap gap) {
        StringBuilder sb = new StringBuilder();
        sb.append("Role: ").append(jobTitle).append('\n');
        if (companyName != null && !companyName.isBlank()) {
            sb.append("Company: ").append(companyName).append('\n');
        }
        if (bg.headline() != null) {
            sb.append("Candidate headline: ").append(bg.headline()).append('\n');
        }
        sb.append("Candidate experience level: ").append(bg.experienceLevel()).append('\n');
        sb.append("Matched skills: ")
                .append(gap.matched().isEmpty() ? "None listed" : String.join(", ", gap.matched()))
                .append('\n');
        sb.append("Missing skills: ")
                .append(gap.missing().isEmpty() ? "None" : String.join(", ", gap.missing()))
                .append('\n');
        return sb.toString();
    }

    private InterviewKitResponse fallbackRecruiterKit(Long applicationId, String jobTitle,
                                                      SkillGap gap, String reason) {
        List<InterviewQuestion> questions = new ArrayList<>();
        String core1 = gap.matched().isEmpty() ? jobTitle : gap.matched().get(0);
        String core2 = gap.matched().size() > 1 ? gap.matched().get(1) : core1;
        String gap1 = gap.missing().isEmpty() ? "New Technologies" : gap.missing().get(0);
        String gap2 = gap.missing().size() > 1 ? gap.missing().get(1) : gap1;

        questions.add(new InterviewQuestion(core1, "CORE_SKILL", "MEDIUM",
                "Walk me through the most complex production issue you debugged involving " + core1 + ".",
                "Clear root-cause analysis, observability habits, and concrete trade-offs."));
        questions.add(new InterviewQuestion(core2, "CORE_SKILL", "HARD",
                "How do you structure and test a maintainable feature using " + core2 + "?",
                "Demonstrates clean abstractions, edge-case handling, and automated testing."));
        questions.add(new InterviewQuestion(gap1, "GAP_PROBE", "EASY",
                "This role uses " + gap1 + ". What adjacent concepts have you worked with, and how would you ramp up in your first two weeks?",
                "Honesty about gaps paired with a structured learning approach."));
        questions.add(new InterviewQuestion(gap2, "GAP_PROBE", "MEDIUM",
                "If you had to evaluate or troubleshoot an unfamiliar service built with " + gap2 + ", where would you start?",
                "Systematic debugging mindset rather than memorized syntax."));
        questions.add(new InterviewQuestion(jobTitle, "SYSTEM_DESIGN", "HARD",
                "Design a reliable, scalable feature typical of a " + jobTitle + " role and explain your key bottlenecks.",
                "Covers data modeling, failure modes, and pragmatic scope trade-offs."));

        return new InterviewKitResponse(
                applicationId, jobTitle, gap.matched(), gap.missing(),
                "Verify hands-on depth in matched skills first, then gauge ramp-up speed on missing stack areas.",
                questions, "TEMPLATE", false, reason
        );
    }

    private InterviewPrepResponse fallbackCandidatePrep(Long applicationId, String jobTitle, String companyName,
                                                        SkillGap gap, String reason) {
        List<String> topics = new ArrayList<>();
        gap.matched().stream().limit(2).forEach(topics::add);
        gap.missing().stream().limit(2).forEach(topics::add);
        if (topics.isEmpty()) {
            topics.add(jobTitle + " fundamentals");
            topics.add("System design & debugging");
        }

        String core = gap.matched().isEmpty() ? jobTitle : gap.matched().get(0);
        String missing = gap.missing().isEmpty() ? "core role fundamentals" : gap.missing().get(0);

        List<PracticeQuestion> questions = List.of(
                new PracticeQuestion(core,
                        "Describe a challenging project where you relied heavily on " + core + ".",
                        "Focus on your specific contribution, technical trade-offs, and measurable impact."),
                new PracticeQuestion(core,
                        "What common pitfalls or performance bottlenecks do you watch for when working with " + core + "?",
                        "Give one concrete example you caught or prevented in real code."),
                new PracticeQuestion(missing,
                        "How would you approach ramping up quickly on " + missing + " if you join the team?",
                        "Connect it to similar tools you already know and outline a realistic first-week plan."),
                new PracticeQuestion("Debugging",
                        "Tell me about a tough bug you tracked down under time pressure.",
                        "Walk through how you isolated variables, checked logs, and prevented regressions."),
                new PracticeQuestion(jobTitle,
                        "How would you design a clean, testable solution for a core " + jobTitle + " workflow?",
                        "Clarify requirements first, then discuss data flow, edge cases, and scaling.")
        );

        return new InterviewPrepResponse(
                applicationId, jobTitle, companyName, gap.matched(), gap.missing(),
                "Double down on concrete stories for your matched skills and review high-level concepts for missing ones.",
                topics, questions,
                "Prepare 2 concise STAR stories from your past projects and practice explaining trade-offs out loud.",
                "TEMPLATE", false, reason
        );
    }

    private static String safeText(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value.trim();
    }

    private static String trimCap(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }

    private static Map<String, Object> buildRecruiterSchema() {
        Map<String, Map<String, Object>> qProps = new LinkedHashMap<>();
        qProps.put("skill", JsonSchemas.string("Target skill or topic"));
        qProps.put("category", JsonSchemas.stringEnum("Question category", "CORE_SKILL", "GAP_PROBE", "SYSTEM_DESIGN"));
        qProps.put("difficulty", JsonSchemas.stringEnum("Difficulty level", "EASY", "MEDIUM", "HARD"));
        qProps.put("question", JsonSchemas.string("Clear, concise technical interview question"));
        qProps.put("whatToLookFor", JsonSchemas.string("One sentence describing what a strong answer includes"));

        Map<String, Map<String, Object>> root = new LinkedHashMap<>();
        root.put("focusSummary", JsonSchemas.string("One or two sentences summarizing the interview strategy"));
        root.put("questions", JsonSchemas.array(JsonSchemas.object(qProps), 5));
        return JsonSchemas.object(root);
    }

    private static Map<String, Object> buildCandidateSchema() {
        Map<String, Map<String, Object>> qProps = new LinkedHashMap<>();
        qProps.put("topic", JsonSchemas.string("Skill or topic tested"));
        qProps.put("question", JsonSchemas.string("Practice interview question"));
        qProps.put("prepHint", JsonSchemas.string("One short sentence on how to answer well"));

        Map<String, Map<String, Object>> root = new LinkedHashMap<>();
        root.put("overview", JsonSchemas.string("One or two sentences summarizing the prep game plan"));
        root.put("focusTopics", JsonSchemas.array(JsonSchemas.string("Short priority revision topic"), 4));
        root.put("practiceQuestions", JsonSchemas.array(JsonSchemas.object(qProps), 5));
        root.put("studyTip", JsonSchemas.string("One short practical study tip"));
        return JsonSchemas.object(root);
    }

    private record BackgroundContext(String headline, String experienceLevel) {
    }

    private record SkillGap(List<String> matched, List<String> missing) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RecruiterAnswer(String focusSummary, List<InterviewQuestion> questions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CandidateAnswer(String overview, List<String> focusTopics,
                                   List<PracticeQuestion> practiceQuestions, String studyTip) {
    }
}