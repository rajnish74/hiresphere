package com.hiresphere.proctoring.dto;

import java.time.Instant;
import java.util.List;

public record ProctoringReportDto(
        Long assignmentId,
        Long testId,
        int integrityScore,
        String riskLevel,
        int tabSwitchCount,
        int pasteBurstCount,
        int copyAttemptCount,
        int fullscreenExitCount,
        int devtoolsCount,
        int plagiarismSimilarityPct,
        Long plagiarismMatchedAssignmentId,
        boolean plagiarismFlagged,
        String summary,
        Instant computedAt,
        List<ProctoringEventDto> events
) {}