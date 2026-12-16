package com.hiresphere.behavioral.service;

import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.behavioral.dto.BehavioralAssessmentDto;
import com.hiresphere.behavioral.dto.SubmitBehavioralRequest;
import com.hiresphere.behavioral.entity.BehavioralAssessment;
import com.hiresphere.behavioral.repository.BehavioralAssessmentRepository;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.notification.stream.NotificationStreamHub;
import com.hiresphere.recruiter.service.CompanyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BehavioralAssessmentService {

    private final BehavioralAssessmentRepository repo;
    private final JobApplicationRepository applicationRepo;
    private final CompanyService companyService;
    private final InAppNotificationService notificationService;
    private final NotificationStreamHub streamHub;

    @Transactional
    public BehavioralAssessmentDto assign(Long recruiterId, Long applicationId) {
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();
        JobApplication app = applicationRepo.findByIdAndCompanyId(applicationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        BehavioralAssessment existing = repo.findByApplicationId(applicationId).orElse(null);
        if (existing != null) {
            return BehavioralAssessmentDto.from(existing, List.of());
        }

        BehavioralAssessment fresh = new BehavioralAssessment();
        fresh.setApplicationId(app.getId());
        fresh.setJobId(app.getJobId());
        fresh.setCompanyId(companyId);
        fresh.setCandidateUserId(app.getCandidateUserId());
        fresh.setRecruiterUserId(recruiterId);
        fresh.setStatus("ASSIGNED");

        BehavioralAssessment saved = repo.save(fresh);

        notificationService.create(
                app.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Behavioral Work-Style Assessment Assigned",
                app.getJobTitle(),
                "Complete 5 short workplace scenarios (~2 min).",
                NotificationTarget.APPLICATION,
                app.getId()
        );
        streamHub.nudge(app.getCandidateUserId());

        return BehavioralAssessmentDto.from(saved, List.of());
    }

    @Transactional(readOnly = true)
    public BehavioralAssessmentDto getForRecruiter(Long recruiterId, Long applicationId) {
        Long companyId = companyService.getOwnCompanySummary(recruiterId).id();
        return repo.findByApplicationIdAndCompanyId(applicationId, companyId)
                .map(b -> BehavioralAssessmentDto.from(b, List.of()))
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public BehavioralAssessmentDto getForCandidate(Long candidateId, Long applicationId) {
        return repo.findByApplicationIdAndCandidateUserId(applicationId, candidateId)
                .map(b -> BehavioralAssessmentDto.from(
                        b, "ASSIGNED".equals(b.getStatus()) ? BehavioralScenarioBank.publicScenarios() : List.of()))
                .orElse(null);
    }

    @Transactional
    public BehavioralAssessmentDto submit(Long candidateId, Long applicationId, SubmitBehavioralRequest req) {
        BehavioralAssessment entity = repo.findByApplicationIdAndCandidateUserId(applicationId, candidateId)
                .orElseThrow(() -> new ResourceNotFoundException("Behavioral assessment not found"));

        if ("COMPLETED".equals(entity.getStatus())) {
            throw new BadRequestException("Behavioral assessment has already been completed.");
        }
        if (req.answers().size() < 5) {
            throw new BadRequestException("Please answer all 5 scenarios before submitting.");
        }

        BehavioralScenarioBank.EvaluationResult eval = BehavioralScenarioBank.evaluate(req.answers());

        String serialized = req.answers().entrySet().stream()
                .map(e -> e.getKey() + ":" + e.getValue())
                .collect(Collectors.joining(","));

        entity.setAnswersJson(serialized);
        entity.setOwnershipScore(eval.ownership());
        entity.setCollaborationScore(eval.collaboration());
        entity.setAdaptabilityScore(eval.adaptability());
        entity.setCommunicationScore(eval.communication());
        entity.setExecutionScore(eval.execution());
        entity.setOverallFitScore(eval.overallFit());
        entity.setArchetype(eval.archetype());
        entity.setSummary(eval.summary());
        entity.setProbeQuestions(String.join("||", eval.probeQuestions()));
        entity.setStatus("COMPLETED");
        entity.setCompletedAt(Instant.now());

        BehavioralAssessment saved = repo.save(entity);

        notificationService.create(
                entity.getRecruiterUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Behavioral Assessment Completed: " + eval.overallFit() + "/100",
                eval.archetype(),
                "5-axis work-style profile and interview probes are ready.",
                NotificationTarget.APPLICATION,
                entity.getApplicationId()
        );
        streamHub.nudge(entity.getRecruiterUserId());

        return BehavioralAssessmentDto.from(saved, List.of());
    }
}