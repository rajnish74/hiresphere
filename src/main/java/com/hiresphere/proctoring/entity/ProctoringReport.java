package com.hiresphere.proctoring.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "proctoring_reports")
@Getter
@Setter
@NoArgsConstructor
public class ProctoringReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assignment_id", nullable = false, unique = true)
    private Long assignmentId;

    @Column(name = "test_id", nullable = false)
    private Long testId;

    @Column(name = "integrity_score", nullable = false)
    private int integrityScore = 100;

    @Column(name = "risk_level", nullable = false, length = 16)
    private String riskLevel = "CLEAN";

    @Column(name = "tab_switch_count", nullable = false)
    private int tabSwitchCount = 0;

    @Column(name = "paste_burst_count", nullable = false)
    private int pasteBurstCount = 0;

    @Column(name = "copy_attempt_count", nullable = false)
    private int copyAttemptCount = 0;

    @Column(name = "fullscreen_exit_count", nullable = false)
    private int fullscreenExitCount = 0;

    @Column(name = "devtools_count", nullable = false)
    private int devtoolsCount = 0;

    @Column(name = "plagiarism_similarity_pct", nullable = false)
    private int plagiarismSimilarityPct = 0;

    @Column(name = "plagiarism_matched_assignment_id")
    private Long plagiarismMatchedAssignmentId;

    @Column(name = "submission_fingerprint", columnDefinition = "TEXT")
    private String submissionFingerprint;

    @Column(length = 500)
    private String summary;

    @Column(name = "computed_at", nullable = false)
    private Instant computedAt = Instant.now();
}