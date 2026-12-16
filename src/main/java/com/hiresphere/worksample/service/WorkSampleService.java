package com.hiresphere.worksample.service;

import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.notification.stream.NotificationStreamHub;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.worksample.dto.*;
import com.hiresphere.worksample.entity.WorkSampleAssignment;
import com.hiresphere.worksample.repository.WorkSampleAssignmentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkSampleService {

    private static final Map<String, Object> DRAFT_SCHEMA = buildDraftSchema();

    private final WorkSampleAssignmentRepository workSampleRepo;
    private final JobApplicationRepository applicationRepo;
    private final CompanyService companyService;
    private final JobQueryService jobQueryService;
    private final InAppNotificationService notificationService;
    private final NotificationStreamHub streamHub;
    private final StructuredAi structuredAi;

    @Transactional(readOnly = true)
    public WorkSampleDraftDto draftWithAi(Long recruiterId, Long applicationId) {
        JobApplication app = loadForRecruiter(recruiterId, applicationId);
        String skills = String.join(", ", jobQueryService.jobSkillMap(app.getJobId()).values());
        String roleContext = "Role: " + app.getJobTitle()
                + (skills.isBlank() ? "" : "\nRequired Skills: " + skills);

        return AiCallContext.with("WORK_SAMPLE_DRAFT", recruiterId, () -> {
            try {
                String system = "You are a Staff Engineering Manager designing a realistic, fair 3-hour take-home work-sample project. Return JSON matching the schema.";
                UntrustedText.Wrapped wrapped = UntrustedText.wrap("ROLE", roleContext, 1000);
                String userPrompt = "Design a concise, practical mini-project with clear functional requirements, edge cases, and deliverables for:\n" + wrapped.block();
                WorkSampleDraftDto draft = structuredAi.ask(system, userPrompt, DRAFT_SCHEMA, WorkSampleDraftDto.class).value();
                if (draft != null && draft.title() != null && !draft.title().isBlank()
                        && draft.brief() != null && !draft.brief().isBlank()) {
                    return draft;
                }
            } catch (AiException e) {
                log.warn("Work-sample AI draft fell back: {}", e.getKind());
            }
            return fallbackDraft(app.getJobTitle(), skills);
        });
    }

    @Transactional
    public WorkSampleAssignmentDto assign(Long recruiterId, Long applicationId, AssignWorkSampleRequest req) {
        JobApplication app = loadForRecruiter(recruiterId, applicationId);
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();

        WorkSampleAssignment entity = workSampleRepo.findByApplicationId(applicationId).orElseGet(() -> {
            WorkSampleAssignment fresh = new WorkSampleAssignment();
            fresh.setApplicationId(app.getId());
            fresh.setJobId(app.getJobId());
            fresh.setCompanyId(companyId);
            fresh.setCandidateUserId(app.getCandidateUserId());
            fresh.setRecruiterUserId(recruiterId);
            return fresh;
        });

        if (!"ASSIGNED".equals(entity.getStatus()) && entity.getId() != null) {
            throw new BadRequestException("Cannot overwrite a work-sample project that has already been submitted.");
        }

        entity.setTitle(req.title().trim());
        entity.setBrief(req.brief().trim());
        entity.setTechStack(blankToNull(req.techStack()));
        entity.setStarterRepoUrl(validateOptionalUrl(req.starterRepoUrl(), "Starter repository URL"));
        entity.setDueAt(Instant.now().plus(req.dueInDays(), ChronoUnit.DAYS));
        entity.setStatus("ASSIGNED");

        WorkSampleAssignment saved = workSampleRepo.save(entity);

        notificationService.create(
                app.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Work-Sample Project Assigned: " + saved.getTitle(),
                app.getJobTitle(),
                "Submit your GitHub repository within " + req.dueInDays() + " day(s).",
                NotificationTarget.APPLICATION,
                app.getId()
        );
        streamHub.nudge(app.getCandidateUserId());

        return WorkSampleAssignmentDto.from(saved);
    }

    @Transactional(readOnly = true)
    public WorkSampleAssignmentDto getForRecruiter(Long recruiterId, Long applicationId) {
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();
        return workSampleRepo.findByApplicationIdAndCompanyId(applicationId, companyId)
                .map(WorkSampleAssignmentDto::from)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public WorkSampleAssignmentDto getForCandidate(Long candidateId, Long applicationId) {
        return workSampleRepo.findByApplicationIdAndCandidateUserId(applicationId, candidateId)
                .map(WorkSampleAssignmentDto::from)
                .orElse(null);
    }

    @Transactional
    public WorkSampleAssignmentDto submit(Long candidateId, Long applicationId, SubmitWorkSampleRequest req) {
        WorkSampleAssignment entity = workSampleRepo.findByApplicationIdAndCandidateUserId(applicationId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Work-sample assignment not found"));

        if ("EVALUATED".equals(entity.getStatus())) {
            throw new BadRequestException("This work-sample project has already been evaluated.");
        }

        entity.setRepoUrl(validateRequiredUrl(req.repoUrl(), "Repository URL"));
        entity.setLiveDemoUrl(validateOptionalUrl(req.liveDemoUrl(), "Live demo URL"));
        entity.setSubmissionNotes(req.submissionNotes().trim());
        entity.setSubmittedAt(Instant.now());
        entity.setStatus("SUBMITTED");

        WorkSampleAssignment saved = workSampleRepo.save(entity);

        notificationService.create(
                entity.getRecruiterUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Work-Sample Submitted: " + entity.getTitle(),
                "Ready for rubric review",
                "Candidate submitted repository link and architecture notes.",
                NotificationTarget.APPLICATION,
                entity.getApplicationId()
        );
        streamHub.nudge(entity.getRecruiterUserId());

        return WorkSampleAssignmentDto.from(saved);
    }

    @Transactional
    public WorkSampleAssignmentDto evaluate(Long recruiterId, Long applicationId, EvaluateWorkSampleRequest req) {
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();
        WorkSampleAssignment entity = workSampleRepo.findByApplicationIdAndCompanyId(applicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Work-sample assignment not found"));

        if ("ASSIGNED".equals(entity.getStatus())) {
            throw new BadRequestException("Candidate has not submitted the project yet.");
        }

        int total = req.codeQualityScore() + req.architectureScore()
                + req.correctnessScore() + req.documentationScore();
        int overallPct = (int) Math.round((total / 20.0) * 100.0);

        entity.setCodeQualityScore(req.codeQualityScore());
        entity.setArchitectureScore(req.architectureScore());
        entity.setCorrectnessScore(req.correctnessScore());
        entity.setDocumentationScore(req.documentationScore());
        entity.setOverallScorePct(overallPct);
        entity.setReviewerFeedback(req.reviewerFeedback().trim());
        entity.setEvaluatedAt(Instant.now());
        entity.setStatus("EVALUATED");

        WorkSampleAssignment saved = workSampleRepo.save(entity);

        notificationService.create(
                entity.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Work-Sample Evaluated: " + overallPct + "%",
                entity.getTitle(),
                "Your project rubric score and feedback are now available.",
                NotificationTarget.APPLICATION,
                entity.getApplicationId()
        );
        streamHub.nudge(entity.getCandidateUserId());

        return WorkSampleAssignmentDto.from(saved);
    }

    private JobApplication loadForRecruiter(Long recruiterId, Long applicationId) {
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();
        return applicationRepo.findByIdAndCompanyId(applicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
    }

    private WorkSampleDraftDto fallbackDraft(String jobTitle, String skills) {
        String stack = skills.isBlank() ? "Java / TypeScript / REST API" : skills;
        String brief = "Build a small, production-minded service relevant to " + jobTitle + ".\n\n"
                + "Core Requirements:\n"
                + "1. Implement clean REST endpoints with input validation and proper HTTP status codes.\n"
                + "2. Persist data cleanly and handle at least 2 edge cases (duplicates, invalid input, or rate limits).\n"
                + "3. Include unit tests covering your core business logic.\n"
                + "4. Write a concise README explaining setup instructions, architecture choices, and tradeoffs.";
        return new WorkSampleDraftDto(
                jobTitle + " — Practical Mini-Service",
                brief,
                stack
        );
    }

    private String validateRequiredUrl(String raw, String field) {
        String trimmed = raw == null ? "" : raw.trim();
        if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) {
            throw new BadRequestException(field + " must start with http:// or https://");
        }
        return trimmed;
    }

    private String validateOptionalUrl(String raw, String field) {
        if (raw == null || raw.isBlank()) return null;
        return validateRequiredUrl(raw, field);
    }

    private String blankToNull(String raw) {
        return (raw == null || raw.isBlank()) ? null : raw.trim();
    }

    private static Map<String, Object> buildDraftSchema() {
        Map<String, Map<String, Object>> props = new LinkedHashMap<>();
        props.put("title", JsonSchemas.string("Short practical project title (max 100 chars)"));
        props.put("brief", JsonSchemas.string("Clear 3-hour work-sample requirements, edge cases, and deliverables"));
        props.put("techStack", JsonSchemas.string("Recommended comma-separated tech stack"));
        return JsonSchemas.object(props);
    }
}