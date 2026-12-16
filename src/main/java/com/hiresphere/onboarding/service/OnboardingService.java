
package com.hiresphere.onboarding.service;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.storage.FileStorageService;
import com.hiresphere.notification.entity.NotificationTarget;
import com.hiresphere.notification.entity.NotificationType;
import com.hiresphere.notification.service.InAppNotificationService;
import com.hiresphere.offer.entity.JobOffer;
import com.hiresphere.offer.repository.JobOfferRepository;
import com.hiresphere.onboarding.dto.*;
import com.hiresphere.onboarding.entity.*;
import com.hiresphere.onboarding.repository.OnboardingPlanRepository;
import com.hiresphere.onboarding.repository.OnboardingTaskRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OnboardingService {

    private static final long MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "png", "jpg", "jpeg");

    private final OnboardingPlanRepository planRepository;
    private final OnboardingTaskRepository taskRepository;
    private final JobApplicationRepository applicationRepository;
    private final JobOfferRepository offerRepository;
    private final CompanyRepository companyRepository;
    private final InAppNotificationService inAppNotifications;
    private final FileStorageService fileStorageService;

    /**
     * Idempotent auto-provisioner called when an application transitions to HIRED.
     */
    @Transactional
    public OnboardingPlanDto ensurePlanForHiredApplication(Long applicationId) {
        Optional<OnboardingPlan> existing = planRepository.findByApplicationId(applicationId);
        if (existing.isPresent()) {
            return toDto(existing.get());
        }

        JobApplication app = applicationRepository.findById(applicationId).orElse(null);
        if (app == null || app.getStatus() != ApplicationStatus.HIRED) {
            return null;
        }

        LocalDate offerJoining = offerRepository.findByApplicationId(applicationId)
                .map(JobOffer::getJoiningDate)
                .orElse(null);

        String defaultWelcome = "Welcome to " + app.getCompanyName()
                + "! Complete your pre-boarding items below before Day 1.";

        return createPlanWithDefaultTasks(app, offerJoining, defaultWelcome);
    }

    @Transactional(readOnly = true)
    public List<HiredCandidateOnboardingRowDto> listCompanyHires(Long recruiterUserId) {
        Company company = requireCompany(recruiterUserId);

        List<JobApplication> hiredApps = applicationRepository
                .findByCompanyIdAndStatusOrderByUpdatedAtDesc(company.getId(), ApplicationStatus.HIRED);

        if (hiredApps.isEmpty()) {
            return List.of();
        }

        List<OnboardingPlan> plans = planRepository.findByCompanyIdOrderByCreatedAtDesc(company.getId());

        Map<Long, OnboardingPlan> planByAppId = plans.stream()
                .collect(Collectors.toMap(OnboardingPlan::getApplicationId, Function.identity(), (a, b) -> a));

        Map<Long, List<OnboardingTask>> tasksByPlanId = plans.isEmpty()
                ? Map.of()
                : taskRepository.findByPlanIdInOrderBySortOrderAscIdAsc(
                        plans.stream().map(OnboardingPlan::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(OnboardingTask::getPlanId));

        List<HiredCandidateOnboardingRowDto> rows = new ArrayList<>();

        for (JobApplication app : hiredApps) {
            OnboardingPlan plan = planByAppId.get(app.getId());

            OnboardingPlanDto planDto = plan != null
                    ? OnboardingPlanDto.from(plan, tasksByPlanId.getOrDefault(plan.getId(), List.of()))
                    : null;

            LocalDate joiningDate = plan != null
                    ? plan.getStartDate()
                    : offerRepository.findByApplicationId(app.getId())
                    .map(JobOffer::getJoiningDate)
                    .orElse(null);

            rows.add(new HiredCandidateOnboardingRowDto(
                    app.getId(),
                    app.getCandidateUserId(),
                    app.getCandidateName(),
                    app.getJobTitle(),
                    app.getUpdatedAt(),
                    joiningDate,
                    planDto
            ));
        }

        return rows;
    }

    @Transactional
    public OnboardingPlanDto startForApplication(
            Long recruiterUserId,
            Long applicationId,
            StartOnboardingRequest req
    ) {
        Company company = requireCompany(recruiterUserId);

        JobApplication app = applicationRepository.findByIdAndCompanyId(applicationId, company.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Application not found for your company"
                ));

        if (app.getStatus() != ApplicationStatus.HIRED) {
            throw new BadRequestException("Onboarding can only be started for HIRED candidates");
        }

        Optional<OnboardingPlan> existing = planRepository.findByApplicationId(applicationId);
        if (existing.isPresent()) {
            return toDto(existing.get());
        }

        LocalDate startDate = (req != null && req.startDate() != null)
                ? req.startDate()
                : offerRepository.findByApplicationId(applicationId)
                .map(JobOffer::getJoiningDate)
                .orElse(null);

        String welcome = (req != null && req.welcomeNote() != null && !req.welcomeNote().isBlank())
                ? req.welcomeNote().trim()
                : "Welcome to " + app.getCompanyName()
                + "! Complete your pre-boarding items below before Day 1.";

        return createPlanWithDefaultTasks(app, startDate, welcome);
    }

    @Transactional
    public OnboardingPlanDto updatePlan(Long recruiterUserId, Long planId, UpdatePlanRequest req) {
        Company company = requireCompany(recruiterUserId);

        OnboardingPlan plan = planRepository.findByIdAndCompanyId(planId, company.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        String cleanNote = (req.welcomeNote() != null && !req.welcomeNote().isBlank())
                ? req.welcomeNote().trim()
                : null;

        plan.updateDetails(req.startDate(), cleanNote);
        planRepository.save(plan);

        return toDto(plan);
    }

    @Transactional
    public OnboardingPlanDto addTask(Long recruiterUserId, Long planId, AddTaskRequest req) {
        Company company = requireCompany(recruiterUserId);

        OnboardingPlan plan = planRepository.findByIdAndCompanyId(planId, company.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        List<OnboardingTask> existing = taskRepository.findByPlanIdOrderBySortOrderAscIdAsc(plan.getId());

        int nextOrder = existing.isEmpty()
                ? 1
                : existing.get(existing.size() - 1).getSortOrder() + 1;

        OnboardingTask task = new OnboardingTask(
                plan.getId(),
                req.title().trim(),
                req.description() != null && !req.description().isBlank()
                        ? req.description().trim()
                        : null,
                req.category(),
                req.ownerType(),
                req.dueDate(),
                nextOrder,
                Boolean.TRUE.equals(req.requiresAttachment())
        );

        taskRepository.save(task);

        return syncAndReturn(plan);
    }

    @Transactional
    public OnboardingPlanDto deleteTask(Long recruiterUserId, Long planId, Long taskId) {
        Company company = requireCompany(recruiterUserId);

        OnboardingPlan plan = planRepository.findByIdAndCompanyId(planId, company.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        OnboardingTask task = taskRepository.findByIdAndPlanId(taskId, plan.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding task not found"
                ));

        taskRepository.delete(task);

        if (task.getAttachmentStorageKey() != null) {
            fileStorageService.deleteQuietly(task.getAttachmentStorageKey());
        }

        return syncAndReturn(plan);
    }

    @Transactional
    public OnboardingPlanDto toggleTaskAsRecruiter(
            Long recruiterUserId,
            Long planId,
            Long taskId,
            ToggleTaskRequest req
    ) {
        Company company = requireCompany(recruiterUserId);

        OnboardingPlan plan = planRepository.findByIdAndCompanyId(planId, company.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        OnboardingTask task = taskRepository.findByIdAndPlanId(taskId, plan.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding task not found"
                ));

        task.setCompletion(req.completed(), recruiterUserId, req.completionNote());
        taskRepository.save(task);

        // Notify candidate when HR/IT marks a task as completed
        if (task.getOwnerType() == TaskOwner.HR && req.completed()) {
            inAppNotifications.create(
                    plan.getCandidateUserId(),
                    NotificationType.APPLICATION_STATUS_CHANGED,
                    plan.getCompanyName() + " updated your onboarding: " + task.getTitle(),
                    (req.completionNote() != null && !req.completionNote().isBlank())
                            ? req.completionNote().trim()
                            : "Marked complete by HR / IT team.",
                    "Open Onboarding in HireSphere to view latest Day-1 details.",
                    NotificationTarget.APPLICATION,
                    plan.getApplicationId()
            );
        }

        return syncAndReturn(plan);
    }

    @Transactional(readOnly = true)
    public List<OnboardingPlanDto> listCandidatePlans(Long candidateUserId) {
        List<OnboardingPlan> plans = planRepository.findByCandidateUserIdOrderByCreatedAtDesc(candidateUserId);

        if (plans.isEmpty()) {
            return List.of();
        }

        Map<Long, List<OnboardingTask>> tasksByPlanId = taskRepository
                .findByPlanIdInOrderBySortOrderAscIdAsc(
                        plans.stream().map(OnboardingPlan::getId).toList()
                )
                .stream()
                .collect(Collectors.groupingBy(OnboardingTask::getPlanId));

        return plans.stream()
                .map(p -> OnboardingPlanDto.from(
                        p,
                        tasksByPlanId.getOrDefault(p.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public OnboardingPlanDto toggleTaskAsCandidate(
            Long candidateUserId,
            Long planId,
            Long taskId,
            ToggleTaskRequest req
    ) {
        OnboardingPlan plan = planRepository.findByIdAndCandidateUserId(planId, candidateUserId)
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        OnboardingTask task = taskRepository.findByIdAndPlanId(taskId, plan.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding task not found"
                ));

        if (task.getOwnerType() != TaskOwner.CANDIDATE) {
            throw new AppException(
                    HttpStatus.FORBIDDEN,
                    "Only HR can update HR/IT onboarding tasks"
            );
        }

        // Strict lock rules for document tasks
        if (task.getReviewStatus() == TaskReviewStatus.VERIFIED && task.isRequiresAttachment()) {
            throw new BadRequestException(
                    "This document has been verified by HR and is locked"
            );
        }

        if (task.isRequiresAttachment()) {
            throw new BadRequestException(
                    "Document tasks are verified by HR after upload and cannot be manually toggled"
            );
        }

        task.setCompletion(req.completed(), candidateUserId, req.completionNote());
        taskRepository.save(task);

        OnboardingPlanDto updated = syncAndReturn(plan);

        // Notify recruiter once candidate completes all candidate-owned tasks
        List<OnboardingTask> tasks = taskRepository.findByPlanIdOrderBySortOrderAscIdAsc(plan.getId());

        List<OnboardingTask> candidateTasks = tasks.stream()
                .filter(t -> t.getOwnerType() == TaskOwner.CANDIDATE)
                .toList();

        if (req.completed()
                && !candidateTasks.isEmpty()
                && candidateTasks.stream().allMatch(OnboardingTask::isCompleted)) {

            companyRepository.findById(plan.getCompanyId()).ifPresent(company ->
                    inAppNotifications.create(
                            company.getOwnerId(),
                            NotificationType.APPLICATION_STATUS_CHANGED,
                            plan.getCandidateName() + " finished all candidate onboarding tasks",
                            plan.getJobTitle() + " · Ready for HR/IT final sign-off",
                            "All candidate-owned onboarding checklist items are completed.",
                            NotificationTarget.APPLICATION,
                            plan.getApplicationId()
                    )
            );
        }

        return updated;
    }

    private OnboardingPlanDto createPlanWithDefaultTasks(
            JobApplication app,
            LocalDate startDate,
            String welcomeNote
    ) {
        OnboardingPlan plan = planRepository.save(new OnboardingPlan(
                app.getId(),
                app.getCompanyId(),
                app.getCandidateUserId(),
                app.getCandidateName(),
                app.getJobTitle(),
                app.getCompanyName(),
                startDate,
                welcomeNote
        ));

        LocalDate today = LocalDate.now();

        LocalDate docsDue = startDate != null
                ? maxDate(today.plusDays(2), startDate.minusDays(7))
                : today.plusDays(5);

        LocalDate hrDue = startDate != null
                ? maxDate(today.plusDays(3), startDate.minusDays(5))
                : today.plusDays(7);

        LocalDate dayOne = startDate != null ? startDate : today.plusDays(14);

        List<OnboardingTask> defaults = List.of(
                new OnboardingTask(
                        plan.getId(),
                        "Upload Government ID & Address Proof",
                        "Share PAN/Aadhaar or Passport copy for HR records and verification.",
                        TaskCategory.DOCUMENTS,
                        TaskOwner.CANDIDATE,
                        docsDue,
                        1,
                        true
                ),
                new OnboardingTask(
                        plan.getId(),
                        "Submit Bank & Tax Details for Payroll",
                        "Provide bank account, IFSC, and tax declaration details for salary setup.",
                        TaskCategory.DOCUMENTS,
                        TaskOwner.CANDIDATE,
                        docsDue,
                        2,
                        true
                ),
                new OnboardingTask(
                        plan.getId(),
                        "Sign NDA & Employee Handbook",
                        "Review and acknowledge confidentiality policy and workplace guidelines.",
                        TaskCategory.COMPLIANCE,
                        TaskOwner.CANDIDATE,
                        docsDue,
                        3,
                        true
                ),
                new OnboardingTask(
                        plan.getId(),
                        "Initiate Background Verification (BGV)",
                        "Trigger employment, education, and identity verification check.",
                        TaskCategory.COMPLIANCE,
                        TaskOwner.HR,
                        hrDue,
                        4
                ),
                new OnboardingTask(
                        plan.getId(),
                        "Provision Work Email & Ship Laptop",
                        "Create corporate Workspace/Slack accounts and dispatch workstation.",
                        TaskCategory.IT_SETUP,
                        TaskOwner.HR,
                        hrDue,
                        5
                ),
                new OnboardingTask(
                        plan.getId(),
                        "Schedule Day-1 Orientation & Buddy Intro",
                        "Send Day-1 calendar invite, team intro, and onboarding buddy details.",
                        TaskCategory.ORIENTATION,
                        TaskOwner.HR,
                        dayOne,
                        6
                )
        );

        List<OnboardingTask> savedTasks = taskRepository.saveAll(defaults);

        inAppNotifications.create(
                app.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                "Your onboarding checklist for " + app.getCompanyName() + " is ready!",
                app.getJobTitle() + " · " + savedTasks.size() + " pre-boarding tasks",
                "Open Onboarding in HireSphere to complete your pre-joining tasks.",
                NotificationTarget.APPLICATION,
                app.getId()
        );

        return OnboardingPlanDto.from(plan, savedTasks);
    }

    @Transactional
    public OnboardingPlanDto uploadTaskAttachment(
            Long candidateUserId,
            Long planId,
            Long taskId,
            MultipartFile file
    ) {
        OnboardingPlan plan = planRepository.findByIdAndCandidateUserId(planId, candidateUserId)
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        OnboardingTask task = taskRepository.findByIdAndPlanId(taskId, plan.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding task not found"
                ));

        if (task.getOwnerType() != TaskOwner.CANDIDATE) {
            throw new AppException(
                    HttpStatus.FORBIDDEN,
                    "Only candidate tasks accept candidate uploads"
            );
        }

        // Prevent replacing an attachment after HR verification
        if (task.getReviewStatus() == TaskReviewStatus.VERIFIED) {
            throw new BadRequestException(
                    "This document is already verified by HR and cannot be replaced"
            );
        }

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a file to upload");
        }

        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new BadRequestException("File size must be 5 MB or less");
        }

        String originalName = file.getOriginalFilename() != null
                ? file.getOriginalFilename()
                : "document.pdf";

        String ext = extractExtension(originalName);

        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException(
                    "Only PDF, PNG, JPG, and JPEG files are supported"
            );
        }

        String oldKey = task.getAttachmentStorageKey();
        String newKey;

        try {
            newKey = fileStorageService.store(file.getInputStream(), ext);
        } catch (IOException ex) {
            throw new AppException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Failed to store uploaded document"
            );
        }

        if (oldKey != null) {
            fileStorageService.deleteQuietly(oldKey);
        }

        String contentType = file.getContentType() != null
                ? file.getContentType()
                : "application/octet-stream";

        task.submitAttachment(newKey, originalName, contentType, candidateUserId);

        taskRepository.save(task);

        OnboardingPlanDto updated = syncAndReturn(plan);

        // Notify recruiter immediately that candidate uploaded a document
        companyRepository.findById(plan.getCompanyId()).ifPresent(company ->
                inAppNotifications.create(
                        company.getOwnerId(),
                        NotificationType.APPLICATION_STATUS_CHANGED,
                        plan.getCandidateName() + " uploaded onboarding document",
                        task.getTitle() + " · " + originalName,
                        "Review the uploaded proof in Post-Hire Onboarding.",
                        NotificationTarget.APPLICATION,
                        plan.getApplicationId()
                )
        );

        return updated;
    }

    @Transactional(readOnly = true)
    public TaskAttachmentDownload downloadAttachmentAsRecruiter(
            Long recruiterUserId,
            Long planId,
            Long taskId
    ) {
        Company company = requireCompany(recruiterUserId);

        OnboardingPlan plan = planRepository.findByIdAndCompanyId(planId, company.getId())
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        return loadAttachment(plan.getId(), taskId);
    }

    @Transactional(readOnly = true)
    public TaskAttachmentDownload downloadAttachmentAsCandidate(
            Long candidateUserId,
            Long planId,
            Long taskId
    ) {
        OnboardingPlan plan = planRepository.findByIdAndCandidateUserId(planId, candidateUserId)
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding plan not found"
                ));

        return loadAttachment(plan.getId(), taskId);
    }

    private TaskAttachmentDownload loadAttachment(Long planId, Long taskId) {
        OnboardingTask task = taskRepository.findByIdAndPlanId(taskId, planId)
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Onboarding task not found"
                ));

        if (task.getAttachmentStorageKey() == null) {
            throw new AppException(
                    HttpStatus.NOT_FOUND,
                    "No document uploaded for this task"
            );
        }

        return new TaskAttachmentDownload(
                fileStorageService.load(task.getAttachmentStorageKey()),
                task.getAttachmentFileName() != null
                        ? task.getAttachmentFileName()
                        : "document",
                task.getAttachmentContentType() != null
                        ? task.getAttachmentContentType()
                        : "application/octet-stream"
        );
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');

        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }

        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private OnboardingPlanDto syncAndReturn(OnboardingPlan plan) {
        List<OnboardingTask> tasks = taskRepository.findByPlanIdOrderBySortOrderAscIdAsc(plan.getId());

        boolean allDone = !tasks.isEmpty()
                && tasks.stream().allMatch(OnboardingTask::isCompleted);

        plan.syncStatus(allDone);
        planRepository.save(plan);

        return OnboardingPlanDto.from(plan, tasks);
    }

    private OnboardingPlanDto toDto(OnboardingPlan plan) {
        List<OnboardingTask> tasks = taskRepository.findByPlanIdOrderBySortOrderAscIdAsc(plan.getId());

        return OnboardingPlanDto.from(plan, tasks);
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(
                        HttpStatus.NOT_FOUND,
                        "Company profile not found"
                ));
    }

    private LocalDate maxDate(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    @Transactional
    public OnboardingPlanDto reviewTaskAsRecruiter(
            Long recruiterUserId, Long planId, Long taskId, ReviewTaskRequest req
    ) {
        Company company = requireCompany(recruiterUserId);
        OnboardingPlan plan = planRepository.findByIdAndCompanyId(planId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Onboarding plan not found"));
        OnboardingTask task = taskRepository.findByIdAndPlanId(taskId, plan.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Onboarding task not found"));

        if (!req.approved() && (req.reviewNote() == null || req.reviewNote().isBlank())) {
            throw new BadRequestException("Please enter a short reason when requesting a re-upload");
        }

        task.applyHrReview(req.approved(), recruiterUserId, req.reviewNote());
        taskRepository.save(task);

        inAppNotifications.create(
                plan.getCandidateUserId(),
                NotificationType.APPLICATION_STATUS_CHANGED,
                req.approved()
                        ? "Document verified: " + task.getTitle()
                        : "Re-upload requested: " + task.getTitle(),
                req.approved()
                        ? plan.getCompanyName() + " verified and locked this item."
                        : req.reviewNote().trim(),
                "Open Onboarding in HireSphere for details.",
                NotificationTarget.APPLICATION,
                plan.getApplicationId()
        );

        return syncAndReturn(plan);
    }
}
