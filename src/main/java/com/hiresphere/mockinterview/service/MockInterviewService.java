package com.hiresphere.mockinterview.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.prompt.PromptTemplate;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.dto.JobRef;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.mockinterview.dto.MockInterviewSessionResponse;
import com.hiresphere.mockinterview.dto.StartMockInterviewRequest;
import com.hiresphere.mockinterview.entity.MockInterviewSession;
import com.hiresphere.mockinterview.entity.MockInterviewTurn;
import com.hiresphere.mockinterview.repository.MockInterviewRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class MockInterviewService {

    public static final String FEATURE_START = "MOCK_INTERVIEW_START";
    public static final String FEATURE_EVAL = "MOCK_INTERVIEW_EVAL";

    private static final Set<String> DIFFICULTIES = Set.of("EASY", "MEDIUM", "HARD");
    private static final Map<String, Object> START_SCHEMA = buildStartSchema();
    private static final Map<String, Object> EVAL_SCHEMA = buildEvalSchema();

    private final MockInterviewRepository repository;
    private final JobQueryService jobQueryService;
    private final StructuredAi ai;

    @Transactional
    public MockInterviewSessionResponse start(Long candidateId, StartMockInterviewRequest req) {
        String difficulty = (req.difficulty() != null && DIFFICULTIES.contains(req.difficulty().toUpperCase()))
                ? req.difficulty().toUpperCase()
                : "MEDIUM";

        String roleTitle;
        List<String> skills = List.of();
        Long jobId = req.jobId();

        if (jobId != null) {
            JobRef job = jobQueryService.getPublicJob(jobId);
            roleTitle = job.title();
            skills = new ArrayList<>(jobQueryService.jobSkillMap(jobId).values());
        } else if (req.customRole() != null && !req.customRole().isBlank()) {
            roleTitle = req.customRole().trim();
        } else {
            roleTitle = "Software Engineer";
        }

        List<GeneratedQuestion> questions = generateQuestions(candidateId, roleTitle, difficulty, skills);

        MockInterviewSession session = new MockInterviewSession();
        session.setCandidateUserId(candidateId);
        session.setJobId(jobId);
        session.setRoleTitle(roleTitle);
        session.setDifficulty(difficulty);
        session.setStatus("IN_PROGRESS");

        int num = 1;
        for (GeneratedQuestion q : questions) {
            session.addTurn(num++, safe(q.topic(), roleTitle), safe(q.question(), "Walk through a challenging technical problem you solved."));
        }

        MockInterviewSession saved = repository.save(session);
        return MockInterviewSessionResponse.from(saved);
    }

    @Transactional
    public MockInterviewSessionResponse submitAnswer(Long candidateId, Long sessionId, int turnNumber, String answer) {
        MockInterviewSession session = repository.findByIdAndCandidateUserId(sessionId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Mock interview session not found"));

        if ("COMPLETED".equals(session.getStatus())) {
            throw new BadRequestException("This mock interview is already completed.");
        }

        MockInterviewTurn turn = session.getTurns().stream()
                .filter(t -> t.getTurnNumber() == turnNumber)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Question not found"));

        String cleanAnswer = answer.trim();
        EvalOutcome eval = evaluateAnswer(candidateId, session.getRoleTitle(), turn.getTopic(), turn.getQuestion(), cleanAnswer);

        turn.setCandidateAnswer(cleanAnswer);
        turn.setScore(eval.score());
        turn.setFeedback(eval.feedback());
        turn.setIdealAnswerHint(eval.idealAnswerHint());
        turn.setAnsweredAt(Instant.now());

        boolean allAnswered = session.getTurns().stream().allMatch(t -> t.getScore() != null);
        if (allAnswered) {
            finalizeSession(session);
        }

        return MockInterviewSessionResponse.from(session);
    }

    @Transactional(readOnly = true)
    public List<MockInterviewSessionResponse> listMine(Long candidateId) {
        return repository.findTop15ByCandidateUserIdOrderByCreatedAtDesc(candidateId)
                .stream()
                .map(MockInterviewSessionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MockInterviewSessionResponse getMine(Long candidateId, Long sessionId) {
        MockInterviewSession session = repository.findByIdAndCandidateUserId(sessionId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Mock interview session not found"));
        return MockInterviewSessionResponse.from(session);
    }

    private void finalizeSession(MockInterviewSession session) {
        double avgOutOf10 = session.getTurns().stream()
                .mapToInt(t -> t.getScore() == null ? 0 : t.getScore())
                .average()
                .orElse(0.0);
        int overall = (int) Math.round(avgOutOf10 * 10);
        int avgWords = (int) Math.round(session.getTurns().stream()
                .mapToInt(t -> t.getCandidateAnswer() == null ? 0 : t.getCandidateAnswer().split("\\s+").length)
                .average()
                .orElse(0.0));

        int clarity = Math.min(100, Math.max(35, overall + (avgWords >= 25 && avgWords <= 180 ? 5 : -5)));
        int communication = Math.min(100, Math.max(40, overall + (avgWords >= 20 ? 3 : -8)));

        session.setStatus("COMPLETED");
        session.setOverallScore(overall);
        session.setTechnicalScore(overall);
        session.setClarityScore(clarity);
        session.setCommunicationScore(communication);
        session.setCompletedAt(Instant.now());
        session.setFinalSummary(overall >= 75
                ? "Strong performance! Your answers showed solid technical fundamentals and clear reasoning."
                : overall >= 50
                ? "Good foundation. Tighten your explanations with concrete trade-offs and real project examples."
                : "Keep practicing! Review the ideal answer hints on each question and structure responses clearly.");
    }

    private List<GeneratedQuestion> generateQuestions(Long userId, String roleTitle, String difficulty, List<String> skills) {
        String facts = "Role: " + roleTitle + "\nDifficulty: " + difficulty + "\nKey Skills: "
                + (skills.isEmpty() ? "General software engineering" : String.join(", ", skills));

        return AiCallContext.with(FEATURE_START, userId, () -> {
            try {
                String system = PromptTemplate.load("mock-interview-start.system").render(Map.of());
                PromptTemplate userTmpl = PromptTemplate.load("mock-interview-start.user");
                UntrustedText.Wrapped wrapped = UntrustedText.wrap("SESSION", facts, 2000);
                StartAnswer ans = ai.ask(system, userTmpl.render(Map.of("facts", wrapped.block())),
                        START_SCHEMA, StartAnswer.class).value();
                if (ans != null && ans.questions() != null && !ans.questions().isEmpty()) {
                    return ans.questions().stream().limit(5).toList();
                }
            } catch (AiException e) {
                log.warn("Mock interview start fell back to template: {}", e.getKind());
            }
            return fallbackQuestions(roleTitle, skills);
        });
    }

    private EvalOutcome evaluateAnswer(Long userId, String role, String topic, String question, String answer) {
        String facts = "Role: " + role + "\nTopic: " + topic + "\nQuestion: " + question + "\nCandidate Answer: " + answer;

        return AiCallContext.with(FEATURE_EVAL, userId, () -> {
            try {
                String system = PromptTemplate.load("mock-interview-eval.system").render(Map.of());
                PromptTemplate userTmpl = PromptTemplate.load("mock-interview-eval.user");
                UntrustedText.Wrapped wrapped = UntrustedText.wrap("EVAL", facts, 5000);
                EvalAnswer ans = ai.ask(system, userTmpl.render(Map.of("facts", wrapped.block())),
                        EVAL_SCHEMA, EvalAnswer.class).value();
                if (ans != null && ans.score() != null) {
                    int clamped = Math.max(0, Math.min(10, ans.score()));
                    return new EvalOutcome(clamped,
                            safe(ans.feedback(), "Good effort—add concrete examples and trade-offs."),
                            safe(ans.idealAnswerHint(), "Cover core concepts, edge cases, and a real project example."));
                }
            } catch (AiException e) {
                log.warn("Mock interview eval fell back to heuristic: {}", e.getKind());
            }
            int words = answer.split("\\s+").length;
            int score = words >= 50 ? 7 : words >= 20 ? 5 : 3;
            return new EvalOutcome(score,
                    "Recorded your response (" + words + " words). Add specific technical trade-offs and concrete examples for a stronger answer.",
                    "Structure your answer with context, your technical decision, edge cases, and measurable results.");
        });
    }

    private List<GeneratedQuestion> fallbackQuestions(String roleTitle, List<String> skills) {
        String s1 = skills.isEmpty() ? roleTitle : skills.get(0);
        String s2 = skills.size() > 1 ? skills.get(1) : "System Design";
        return List.of(
                new GeneratedQuestion("Introduction", "Briefly introduce your background and the project you are most proud of for this " + roleTitle + " role."),
                new GeneratedQuestion(s1, "Explain a tricky bug or performance bottleneck you solved using " + s1 + "."),
                new GeneratedQuestion(s2, "What are the most important design trade-offs you consider when working with " + s2 + "?"),
                new GeneratedQuestion("Debugging", "How do you diagnose an issue that only appears in production and not locally?"),
                new GeneratedQuestion("Architecture", "How would you design a scalable, fault-tolerant core workflow for a " + roleTitle + " team?")
        );
    }

    private static String safe(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }

    private static Map<String, Object> buildStartSchema() {
        Map<String, Map<String, Object>> qProps = new LinkedHashMap<>();
        qProps.put("topic", JsonSchemas.string("Short topic or skill name"));
        qProps.put("question", JsonSchemas.string("Clear spoken-friendly interview question"));
        return JsonSchemas.object(Map.of("questions", JsonSchemas.array(JsonSchemas.object(qProps), 5)));
    }

    private static Map<String, Object> buildEvalSchema() {
        Map<String, Map<String, Object>> props = new LinkedHashMap<>();
        props.put("score", JsonSchemas.integer("Score from 0 to 10"));
        props.put("feedback", JsonSchemas.string("1-2 sentences of specific constructive feedback"));
        props.put("idealAnswerHint", JsonSchemas.string("1 short sentence describing what a strong answer covers"));
        return JsonSchemas.object(props);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GeneratedQuestion(String topic, String question) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record StartAnswer(List<GeneratedQuestion> questions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EvalAnswer(Integer score, String feedback, String idealAnswerHint) {
    }

    private record EvalOutcome(int score, String feedback, String idealAnswerHint) {
    }
}