package com.hiresphere.screening.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.prompt.PromptTemplate;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.application.dto.RecruiterApplicationResponse;
import com.hiresphere.application.dto.StatusChangeRequest;
import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.service.JobApplicationService;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.dto.JobRef;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.notification.stream.NotificationStreamHub;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.screening.dto.SaveScreeningTestRequest;
import com.hiresphere.screening.dto.SaveScreeningTestRequest.QuestionInput;
import com.hiresphere.screening.dto.ScreeningAssignmentResponse;
import com.hiresphere.screening.dto.ScreeningTestResponse;
import com.hiresphere.screening.dto.SubmitScreeningRequest;
import com.hiresphere.screening.entity.JobScreeningQuestion;
import com.hiresphere.screening.entity.JobScreeningTest;
import com.hiresphere.screening.entity.ScreeningAssignment;
import com.hiresphere.screening.repository.JobScreeningTestRepository;
import com.hiresphere.screening.repository.ScreeningAssignmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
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
public class ScreeningService {

    private static final Set<String> VALID_OPTS = Set.of("A", "B", "C", "D");
    private static final Map<String, Object> DRAFT_SCHEMA = buildDraftSchema();

    private final JobScreeningTestRepository testRepository;
    private final ScreeningAssignmentRepository assignmentRepository;
    private final CompanyService companyService;
    private final JobQueryService jobQueryService;
    private final JobApplicationService applicationService;
    private final InAppNotificationService notificationService;
    private final NotificationStreamHub streamHub;
    private final StructuredAi ai;

    @Transactional
    public ScreeningTestResponse saveTest(Long recruiterId, Long jobId, SaveScreeningTestRequest req) {
        verifyJobOwnership(recruiterId, jobId);

        JobScreeningTest test = testRepository.findByJobId(jobId).orElseGet(() -> {
            JobScreeningTest fresh = new JobScreeningTest();
            fresh.setJobId(jobId);
            fresh.setRecruiterUserId(recruiterId);
            return fresh;
        });

        test.setTitle(req.title().trim());
        test.setPassCutoffPct(req.passCutoffPct());
        test.setTimeLimitMinutes(req.timeLimitMinutes());
        test.setAutoShortlist(req.autoShortlist());
        test.getQuestions().clear();

        int idx = 1;
        for (QuestionInput q : req.questions()) {
            String correct = normalizeOption(q.correctOption());
            if (correct == null) {
                throw new BadRequestException("Correct option must be A, B, C, or D.");
            }
            test.addQuestion(idx++, q.questionText().trim(), q.optionA().trim(),
                    q.optionB().trim(), q.optionC().trim(), q.optionD().trim(), correct);
        }

        return ScreeningTestResponse.from(testRepository.save(test), true);
    }

    @Transactional(readOnly = true)
    public ScreeningTestResponse getTestForRecruiter(Long recruiterId, Long jobId) {
        verifyJobOwnership(recruiterId, jobId);
        return testRepository.findByJobId(jobId)
                .map(t -> ScreeningTestResponse.from(t, true))
                .orElse(null);
    }

    public List<QuestionInput> draftAiQuestions(Long recruiterId, Long jobId) {
        JobRef job = verifyJobOwnership(recruiterId, jobId);
        String skills = String.join(", ", jobQueryService.jobSkillMap(jobId).values());
        String facts = "Topic: " + job.title() + (skills.isBlank() ? "" : " (" + skills + ")") + "\nDifficulty: MEDIUM\nCount: 5";

        return AiCallContext.with("SCREENING_DRAFT", recruiterId, () -> {
            try {
                String system = PromptTemplate.load("skill-assessment.system").render(Map.of());
                PromptTemplate userTmpl = PromptTemplate.load("skill-assessment.user");
                UntrustedText.Wrapped wrapped = UntrustedText.wrap("QUIZ", facts, 1200);
                DraftAnswer ans = ai.ask(system, userTmpl.render(Map.of("facts", wrapped.block())),
                        DRAFT_SCHEMA, DraftAnswer.class).value();
                if (ans != null && ans.questions() != null && !ans.questions().isEmpty()) {
                    return ans.questions().stream().limit(5).toList();
                }
            } catch (AiException e) {
                log.warn("Screening AI draft fell back: {}", e.getKind());
            }
            return List.of(
                    new QuestionInput("Which principle best improves API scalability for a " + job.title() + " role?",
                            "Stateless services with proper indexing and caching",
                            "Storing all session state in local RAM without clustering",
                            "Running full table scans on every request",
                            "Disabling connection pooling", "A"),
                    new QuestionInput("What is the safest way to handle database schema evolution in production?",
                            "Manual ad-hoc SQL edits directly in prod",
                            "Versioned migrations (e.g. Flyway/Liquibase)",
                            "Dropping and recreating tables on deploy",
                            "Disabling constraints", "B")
            );
        });
    }

    @Transactional
    public ScreeningAssignmentResponse assignToApplication(Long recruiterId, Long applicationId) {
        RecruiterApplicationResponse app = applicationService.getForRecruiter(recruiterId, applicationId);
        if (app.status() != ApplicationStatus.APPLIED
                && app.status() != ApplicationStatus.SHORTLISTED) {
            throw new AppException(HttpStatus.CONFLICT,
                    "Round 1 OA can only be assigned to Applied or Shortlisted candidates");
        }
        JobScreeningTest test = testRepository.findByJobId(app.jobId())
                .orElseThrow(() -> new BadRequestException("Create a Round 1 Screening Test for this job first."));

        ScreeningAssignment existing = assignmentRepository.findByApplicationId(applicationId).orElse(null);
        if (existing != null) {
            return ScreeningAssignmentResponse.from(existing, test, false, false);
        }

        ScreeningAssignment assignment = new ScreeningAssignment();
        assignment.setTestId(test.getId());
        assignment.setApplicationId(applicationId);
        assignment.setCandidateUserId(app.candidateUserId());
        assignment.setRecruiterUserId(recruiterId);
        assignment.setTotalQuestions(test.getQuestions().size());
        assignment.setStatus("ASSIGNED");

        ScreeningAssignment saved = assignmentRepository.save(assignment);

        notificationService.create(
                app.candidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Round 1 Assessment Assigned: " + test.getTitle(),
                app.jobTitle(),
                "Complete your " + test.getTimeLimitMinutes() + "-minute screening test inside My Applications.",
                NotificationTarget.APPLICATION,
                applicationId
        );
        streamHub.nudge(app.candidateUserId());

        return ScreeningAssignmentResponse.from(saved, test, false, false);
    }

    @Transactional(readOnly = true)
    public ScreeningAssignmentResponse getForRecruiter(Long recruiterId, Long applicationId) {
        applicationService.getForRecruiter(recruiterId, applicationId);
        return assignmentRepository.findByApplicationId(applicationId)
                .map(a -> {
                    JobScreeningTest test = testRepository.findWithQuestionsById(a.getTestId())
                            .orElseThrow(() -> new ResourceNotFoundException("Screening test not found"));
                    return ScreeningAssignmentResponse.from(a, test, false, false);
                })
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public ScreeningAssignmentResponse getForCandidate(Long candidateId, Long applicationId) {
        applicationService.getMine(candidateId, applicationId);
        return assignmentRepository.findByApplicationId(applicationId)
                .map(a -> {
                    JobScreeningTest test = testRepository.findWithQuestionsById(a.getTestId())
                            .orElseThrow(() -> new ResourceNotFoundException("Screening test not found"));
                    boolean showQuestions = "ASSIGNED".equals(a.getStatus());
                    return ScreeningAssignmentResponse.from(a, test, showQuestions, false);
                })
                .orElse(null);
    }

    @Transactional
    public ScreeningAssignmentResponse submitByCandidate(Long candidateId, Long assignmentId, SubmitScreeningRequest req) {
        ScreeningAssignment assignment = assignmentRepository.findByIdAndCandidateUserId(assignmentId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Screening assignment not found"));

        if ("COMPLETED".equals(assignment.getStatus())) {
            throw new BadRequestException("You have already submitted this screening test.");
        }

        JobScreeningTest test = testRepository.findWithQuestionsById(assignment.getTestId())
                .orElseThrow(() -> new ResourceNotFoundException("Screening test not found"));

        int correct = 0;
        for (JobScreeningQuestion q : test.getQuestions()) {
            String chosen = normalizeOption(req.answers().get(q.getQuestionIndex()));
            if (chosen != null && chosen.equals(q.getCorrectOption())) {
                correct++;
            }
        }

        int total = Math.max(1, test.getQuestions().size());
        int scorePct = (int) Math.round((correct * 100.0) / total);
        boolean passed = scorePct >= test.getPassCutoffPct();

        assignment.setCorrectCount(correct);
        assignment.setTotalQuestions(total);
        assignment.setScorePct(scorePct);
        assignment.setPassed(passed);
        assignment.setTabSwitchCount(req.tabSwitchCount());
        assignment.setStatus("COMPLETED");
        assignment.setCompletedAt(Instant.now());

        if (passed && test.isAutoShortlist()) {
            try {
                RecruiterApplicationResponse app = applicationService.getForRecruiter(
                        assignment.getRecruiterUserId(), assignment.getApplicationId());
                if (app.status() == ApplicationStatus.APPLIED) {
                    applicationService.changeStatus(
                            assignment.getRecruiterUserId(),
                            assignment.getApplicationId(),
                            new StatusChangeRequest(ApplicationStatus.SHORTLISTED,
                                    "Auto-shortlisted after passing Round 1 OA (" + scorePct + "%).")
                    );
                }
            } catch (Exception e) {
                log.warn("Auto-shortlist skipped: {}", e.getMessage());
            }
        }

        notificationService.create(
                assignment.getRecruiterUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Screening OA Submitted: " + scorePct + "% (" + (passed ? "PASSED" : "FAILED") + ")",
                test.getTitle(),
                "Tab switches detected: " + req.tabSwitchCount(),
                NotificationTarget.APPLICATION,
                assignment.getApplicationId()
        );
        streamHub.nudge(assignment.getRecruiterUserId());

        return ScreeningAssignmentResponse.from(assignment, test, false, false);
    }

    private JobRef verifyJobOwnership(Long recruiterId, Long jobId) {
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();
        return jobQueryService.getCompanyJob(companyId, jobId);
    }

    private static String normalizeOption(String opt) {
        if (opt == null) return null;
        String up = opt.trim().toUpperCase(Locale.ROOT);
        return VALID_OPTS.contains(up) ? up : null;
    }

    private static Map<String, Object> buildDraftSchema() {
        Map<String, Map<String, Object>> q = new LinkedHashMap<>();
        q.put("questionText", JsonSchemas.string("Clear technical or aptitude MCQ"));
        q.put("optionA", JsonSchemas.string("Option A"));
        q.put("optionB", JsonSchemas.string("Option B"));
        q.put("optionC", JsonSchemas.string("Option C"));
        q.put("optionD", JsonSchemas.string("Option D"));
        q.put("correctOption", JsonSchemas.stringEnum("Correct letter", "A", "B", "C", "D"));
        return JsonSchemas.object(Map.of("questions", JsonSchemas.array(JsonSchemas.object(q), 5)));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record DraftAnswer(List<QuestionInput> questions) {
    }
}