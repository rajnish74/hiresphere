package com.hiresphere.proctoring.service;

import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.proctoring.dto.ProctoringEventDto;
import com.hiresphere.proctoring.dto.ProctoringReportDto;
import com.hiresphere.proctoring.dto.RecordTelemetryRequest;
import com.hiresphere.proctoring.entity.ProctoringEvent;
import com.hiresphere.proctoring.entity.ProctoringReport;
import com.hiresphere.proctoring.repository.ProctoringEventRepository;
import com.hiresphere.proctoring.repository.ProctoringReportRepository;
import com.hiresphere.screening.entity.ScreeningAssignment;
import com.hiresphere.screening.repository.ScreeningAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ProctoringTelemetryService {

    private static final Set<String> ALLOWED_EVENTS = Set.of(
            "TAB_SWITCH", "WINDOW_BLUR", "PASTE_BURST",
            "COPY_ATTEMPT", "FULLSCREEN_EXIT", "DEVTOOLS_OPEN",
            "FAST_ANSWER", "SUBMISSION_SNAPSHOT"
    );

    private final ProctoringEventRepository eventRepo;
    private final ProctoringReportRepository reportRepo;
    private final ScreeningAssignmentRepository assignmentRepo;

    @Transactional
    public ProctoringReportDto recordCandidateEvent(Long candidateUserId, Long assignmentId, RecordTelemetryRequest req) {
        ScreeningAssignment assignment = assignmentRepo.findByIdAndCandidateUserId(assignmentId, candidateUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Screening assignment not found"));

        String eventType = req.eventType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_EVENTS.contains(eventType)) {
            throw new BadRequestException("Unsupported telemetry event type: " + eventType);
        }

        if (!"SUBMISSION_SNAPSHOT".equals(eventType)) {
            ProctoringEvent ev = new ProctoringEvent();
            ev.setAssignmentId(assignment.getId());
            ev.setCandidateUserId(candidateUserId);
            ev.setEventType(eventType);
            ev.setSeverity(severityOf(eventType));
            ev.setDetail(trimDetail(req.detail()));
            eventRepo.save(ev);
        }

        ProctoringReport report = recomputeInternal(assignment, req.submissionFingerprint());
        return toDto(report, eventRepo.findByAssignmentIdOrderByOccurredAtDesc(assignment.getId()));
    }

    @Transactional
    public ProctoringReportDto getReportForRecruiter(Long recruiterUserId, boolean isAdmin, Long assignmentId) {
        ScreeningAssignment assignment = loadForRecruiter(recruiterUserId, isAdmin, assignmentId);
        ProctoringReport report = reportRepo.findByAssignmentId(assignment.getId())
                .orElseGet(() -> recomputeInternal(assignment, null));
        return toDto(report, eventRepo.findByAssignmentIdOrderByOccurredAtDesc(assignment.getId()));
    }

    @Transactional
    public ProctoringReportDto recomputeForRecruiter(Long recruiterUserId, boolean isAdmin, Long assignmentId) {
        ScreeningAssignment assignment = loadForRecruiter(recruiterUserId, isAdmin, assignmentId);
        ProctoringReport report = recomputeInternal(assignment, null);
        return toDto(report, eventRepo.findByAssignmentIdOrderByOccurredAtDesc(assignment.getId()));
    }

    private ScreeningAssignment loadForRecruiter(Long recruiterUserId, boolean isAdmin, Long assignmentId) {
        ScreeningAssignment assignment = assignmentRepo.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Screening assignment not found"));
        if (!isAdmin && !assignment.getRecruiterUserId().equals(recruiterUserId)) {
            throw new ResourceNotFoundException("Screening assignment not found");
        }
        return assignment;
    }

    private ProctoringReport recomputeInternal(ScreeningAssignment assignment, String incomingFingerprint) {
        List<ProctoringEvent> events = eventRepo.findByAssignmentIdOrderByOccurredAtDesc(assignment.getId());
        ProctoringReport report = reportRepo.findByAssignmentId(assignment.getId()).orElseGet(() -> {
            ProctoringReport fresh = new ProctoringReport();
            fresh.setAssignmentId(assignment.getId());
            fresh.setTestId(assignment.getTestId());
            return fresh;
        });

        if (incomingFingerprint != null && !incomingFingerprint.isBlank()) {
            report.setSubmissionFingerprint(incomingFingerprint.trim());
        }

        int tabSwitches = 0;
        int windowBlurs = 0;
        int pasteBursts = 0;
        int copyAttempts = 0;
        int fullscreenExits = 0;
        int devtools = 0;
        int fastAnswers = 0;

        for (ProctoringEvent ev : events) {
            switch (ev.getEventType()) {
                case "TAB_SWITCH" -> tabSwitches++;
                case "WINDOW_BLUR" -> windowBlurs++;
                case "PASTE_BURST" -> pasteBursts++;
                case "COPY_ATTEMPT" -> copyAttempts++;
                case "FULLSCREEN_EXIT" -> fullscreenExits++;
                case "DEVTOOLS_OPEN" -> devtools++;
                case "FAST_ANSWER" -> fastAnswers++;
                default -> {}
            }
        }

        // Include legacy tabSwitchCount recorded directly on ScreeningAssignment if higher
        tabSwitches = Math.max(tabSwitches, assignment.getTabSwitchCount());

        // Cross-candidate 3-gram Jaccard plagiarism check across same testId
        int maxSimilarity = 0;
        Long matchedAssignmentId = null;
        if (report.getSubmissionFingerprint() != null && report.getSubmissionFingerprint().length() >= 12) {
            Set<String> myShingles = buildShingles(report.getSubmissionFingerprint());
            List<ProctoringReport> peers = reportRepo.findByTestIdAndAssignmentIdNot(
                    assignment.getTestId(), assignment.getId());
            for (ProctoringReport peer : peers) {
                if (peer.getSubmissionFingerprint() == null || peer.getSubmissionFingerprint().length() < 12) {
                    continue;
                }
                int sim = jaccardPercent(myShingles, buildShingles(peer.getSubmissionFingerprint()));
                if (sim > maxSimilarity) {
                    maxSimilarity = sim;
                    matchedAssignmentId = peer.getAssignmentId();
                }
            }
        }

        // Weighted Integrity Score (100 baseline)
        int penalty = 0;
        if (tabSwitches > 0) {
            penalty += 4 + Math.max(0, tabSwitches - 1) * 8;
        }
        penalty += Math.min(15, windowBlurs * 3);
        penalty += pasteBursts * 18;
        penalty += devtools * 20;
        penalty += fullscreenExits * 10;
        penalty += copyAttempts * 8;
        penalty += fastAnswers * 6;
        if (maxSimilarity >= 75) {
            penalty += 30;
        } else if (maxSimilarity >= 60) {
            penalty += 15;
        }

        int score = Math.max(0, Math.min(100, 100 - penalty));
        String riskLevel = score >= 80 ? "CLEAN" : (score >= 55 ? "REVIEW" : "HIGH_RISK");

        report.setTabSwitchCount(tabSwitches);
        report.setPasteBurstCount(pasteBursts);
        report.setCopyAttemptCount(copyAttempts);
        report.setFullscreenExitCount(fullscreenExits);
        report.setDevtoolsCount(devtools);
        report.setPlagiarismSimilarityPct(maxSimilarity);
        report.setPlagiarismMatchedAssignmentId(maxSimilarity >= 60 ? matchedAssignmentId : null);
        report.setIntegrityScore(score);
        report.setRiskLevel(riskLevel);
        report.setSummary(buildSummary(riskLevel, tabSwitches, pasteBursts, devtools, maxSimilarity));
        report.setComputedAt(Instant.now());

        return reportRepo.save(report);
    }

    private Set<String> buildShingles(String raw) {
        String clean = raw.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
        Set<String> shingles = new HashSet<>();
        if (clean.length() < 5) {
            if (!clean.isEmpty()) shingles.add(clean);
            return shingles;
        }
        int k = 4;
        for (int i = 0; i <= clean.length() - k; i++) {
            shingles.add(clean.substring(i, i + k));
        }
        return shingles;
    }

    private int jaccardPercent(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int intersection = 0;
        for (String s : a) {
            if (b.contains(s)) intersection++;
        }
        int union = a.size() + b.size() - intersection;
        return union == 0 ? 0 : (int) Math.round((intersection * 100.0) / union);
    }

    private String severityOf(String eventType) {
        return switch (eventType) {
            case "PASTE_BURST", "DEVTOOLS_OPEN" -> "HIGH";
            case "TAB_SWITCH", "FULLSCREEN_EXIT", "COPY_ATTEMPT" -> "MEDIUM";
            default -> "LOW";
        };
    }

    private String buildSummary(String riskLevel, int tabs, int pastes, int devtools, int sim) {
        if ("CLEAN".equals(riskLevel)) {
            return "No significant proctoring anomalies or cross-candidate overlap detected.";
        }
        List<String> flags = new ArrayList<>();
        if (tabs > 0) flags.add(tabs + " tab switch(es)");
        if (pastes > 0) flags.add(pastes + " large paste burst(s)");
        if (devtools > 0) flags.add(devtools + " DevTools attempt(s)");
        if (sim >= 60) flags.add(sim + "% peer submission overlap");
        return "Flagged for human review: " + String.join(", ", flags) + ".";
    }

    private String trimDetail(String detail) {
        if (detail == null) return null;
        String t = detail.trim();
        return t.length() <= 400 ? t : t.substring(0, 400);
    }

    private ProctoringReportDto toDto(ProctoringReport r, List<ProctoringEvent> events) {
        List<ProctoringEventDto> eventDtos = events.stream()
                .map(e -> new ProctoringEventDto(
                        e.getId(), e.getEventType(), e.getSeverity(), e.getDetail(), e.getOccurredAt()))
                .toList();
        return new ProctoringReportDto(
                r.getAssignmentId(),
                r.getTestId(),
                r.getIntegrityScore(),
                r.getRiskLevel(),
                r.getTabSwitchCount(),
                r.getPasteBurstCount(),
                r.getCopyAttemptCount(),
                r.getFullscreenExitCount(),
                r.getDevtoolsCount(),
                r.getPlagiarismSimilarityPct(),
                r.getPlagiarismMatchedAssignmentId(),
                r.getPlagiarismSimilarityPct() >= 60,
                r.getSummary(),
                r.getComputedAt(),
                eventDtos
        );
    }
}