package com.hiresphere.assessment.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.prompt.PromptTemplate;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.assessment.dto.AssessmentResponse;
import com.hiresphere.assessment.dto.StartAssessmentRequest;
import com.hiresphere.assessment.dto.VerifiedSkillBadge;
import com.hiresphere.assessment.entity.SkillAssessment;
import com.hiresphere.assessment.entity.SkillAssessmentQuestion;
import com.hiresphere.assessment.repository.SkillAssessmentRepository;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class SkillAssessmentService {

    public static final String FEATURE = "SKILL_ASSESSMENT";
    private static final int PASS_THRESHOLD_PCT = 70;
    private static final int TIME_LIMIT_SECONDS = 300;
    private static final Set<String> VALID_OPTIONS = Set.of("A", "B", "C", "D");
    private static final Set<String> DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");
    private static final Map<String, Object> SCHEMA = buildSchema();

    private final SkillAssessmentRepository repository;
    private final StructuredAi ai;

    @Transactional
    public AssessmentResponse start(Long candidateId, StartAssessmentRequest req) {
        String topic = req.topic().trim();
        String difficulty = (req.difficulty() != null && DIFFICULTIES.contains(req.difficulty().toUpperCase(Locale.ROOT)))
                ? req.difficulty().toUpperCase(Locale.ROOT)
                : "MEDIUM";

        List<GeneratedMcq> questions = generateQuestions(candidateId, topic, difficulty);

        SkillAssessment assessment = new SkillAssessment();
        assessment.setCandidateUserId(candidateId);
        assessment.setSkillTopic(topic);
        assessment.setDifficulty(difficulty);
        assessment.setTotalQuestions(questions.size());
        assessment.setTimeLimitSeconds(TIME_LIMIT_SECONDS);
        assessment.setStatus("IN_PROGRESS");

        int idx = 1;
        for (GeneratedMcq q : questions) {
            String correct = normalizeOption(q.correctOption());
            assessment.addQuestion(idx++, safe(q.questionText(), "Question"),
                    safe(q.optionA(), "Option A"), safe(q.optionB(), "Option B"),
                    safe(q.optionC(), "Option C"), safe(q.optionD(), "Option D"),
                    correct != null ? correct : "A",
                    safe(q.explanation(), "Review core fundamentals for this topic."));
        }

        return AssessmentResponse.from(repository.save(assessment));
    }

    @Transactional
    public AssessmentResponse submit(Long candidateId, Long assessmentId, Map<Integer, String> answers) {
        SkillAssessment assessment = repository.findByIdAndCandidateUserId(assessmentId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Assessment not found"));

        if ("COMPLETED".equals(assessment.getStatus())) {
            throw new BadRequestException("This assessment has already been submitted.");
        }

        int correct = 0;
        for (SkillAssessmentQuestion q : assessment.getQuestions()) {
            String chosen = normalizeOption(answers.get(q.getQuestionIndex()));
            q.setSelectedOption(chosen);
            if (chosen != null && chosen.equals(q.getCorrectOption())) {
                correct++;
            }
        }

        int total = Math.max(1, assessment.getQuestions().size());
        int scorePct = (int) Math.round((correct * 100.0) / total);

        assessment.setCorrectCount(correct);
        assessment.setScorePct(scorePct);
        assessment.setPassed(scorePct >= PASS_THRESHOLD_PCT);
        assessment.setStatus("COMPLETED");
        assessment.setCompletedAt(Instant.now());

        return AssessmentResponse.from(assessment);
    }

    @Transactional(readOnly = true)
    public List<AssessmentResponse> listMine(Long candidateId) {
        return repository.findTop20ByCandidateUserIdOrderByStartedAtDesc(candidateId)
                .stream()
                .map(AssessmentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VerifiedSkillBadge> getVerifiedBadges(Long candidateUserId) {
        List<SkillAssessment> passed = repository
                .findByCandidateUserIdAndPassedTrueOrderByScorePctDesc(candidateUserId);
        Map<String, VerifiedSkillBadge> bestByTopic = new LinkedHashMap<>();
        for (SkillAssessment a : passed) {
            String key = a.getSkillTopic().toLowerCase(Locale.ROOT);
            bestByTopic.putIfAbsent(key, new VerifiedSkillBadge(
                    a.getSkillTopic(),
                    a.getScorePct() != null ? a.getScorePct() : 70,
                    a.getDifficulty(),
                    a.getCompletedAt() != null ? a.getCompletedAt() : a.getStartedAt()
            ));
        }
        return List.copyOf(bestByTopic.values());
    }

    private List<GeneratedMcq> generateQuestions(Long userId, String topic, String difficulty) {
        String facts = "Topic: " + topic + "\nDifficulty: " + difficulty + "\nCount: 5";
        return AiCallContext.with(FEATURE, userId, () -> {
            try {
                String system = PromptTemplate.load("skill-assessment.system").render(Map.of());
                PromptTemplate userTmpl = PromptTemplate.load("skill-assessment.user");
                UntrustedText.Wrapped wrapped = UntrustedText.wrap("QUIZ", facts, 1000);
                McqAnswer ans = ai.ask(system, userTmpl.render(Map.of("facts", wrapped.block())),
                        SCHEMA, McqAnswer.class).value();
                if (ans != null && ans.questions() != null && ans.questions().size() >= 3) {
                    return ans.questions().stream().limit(5).toList();
                }
            } catch (AiException e) {
                log.warn("Skill assessment generation fell back to template: {}", e.getKind());
            }
            return fallbackQuestions(topic);
        });
    }

    private List<GeneratedMcq> fallbackQuestions(String topic) {
        return List.of(
                new GeneratedMcq("Which practice most improves maintainability in a " + topic + " codebase?",
                        "Writing small, single-responsibility modules with clear tests",
                        "Putting all logic into a single global file",
                        "Avoiding version control for speed",
                        "Hardcoding credentials directly in source files",
                        "A", "Small cohesive modules with automated tests reduce bugs and simplify refactoring."),
                new GeneratedMcq("What is the primary purpose of indexing in relational databases?",
                        "Compressing JSON payloads",
                        "Speeding up read queries at the cost of extra write/storage overhead",
                        "Replacing primary keys completely",
                        "Disabling ACID transactions",
                        "B", "Indexes accelerate lookups while adding modest overhead on inserts and updates."),
                new GeneratedMcq("Which HTTP status code best represents an unauthorized request with a missing/invalid token?",
                        "200 OK", "301 Moved Permanently", "401 Unauthorized", "503 Service Unavailable",
                        "C", "401 indicates missing or invalid authentication credentials."),
                new GeneratedMcq("What is the time complexity of looking up a key in a well-distributed hash map?",
                        "O(n^2)", "O(n)", "O(log n)", "O(1) average",
                        "D", "Hash maps provide O(1) average-case lookup."),
                new GeneratedMcq("In " + topic + " production systems, why is structured logging preferred over plain print statements?",
                        "It enables fast filtering, tracing, and alerting in log aggregators",
                        "It removes the need for error handling",
                        "It guarantees zero latency",
                        "It automatically fixes runtime exceptions",
                        "A", "Structured logs are machine-parseable for observability and debugging.")
        );
    }

    private static String normalizeOption(String opt) {
        if (opt == null) return null;
        String up = opt.trim().toUpperCase(Locale.ROOT);
        return VALID_OPTIONS.contains(up) ? up : null;
    }

    private static String safe(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Map<String, Object>> q = new LinkedHashMap<>();
        q.put("questionText", JsonSchemas.string("Clear technical or aptitude MCQ question"));
        q.put("optionA", JsonSchemas.string("Choice A"));
        q.put("optionB", JsonSchemas.string("Choice B"));
        q.put("optionC", JsonSchemas.string("Choice C"));
        q.put("optionD", JsonSchemas.string("Choice D"));
        q.put("correctOption", JsonSchemas.stringEnum("Correct letter", "A", "B", "C", "D"));
        q.put("explanation", JsonSchemas.string("One sentence explanation of the correct answer"));
        return JsonSchemas.object(Map.of("questions", JsonSchemas.array(JsonSchemas.object(q), 5)));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeneratedMcq(String questionText, String optionA, String optionB,
                                String optionC, String optionD, String correctOption, String explanation) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record McqAnswer(List<GeneratedMcq> questions) {
    }
}