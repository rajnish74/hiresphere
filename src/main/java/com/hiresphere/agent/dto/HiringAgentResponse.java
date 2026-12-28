package com.hiresphere.agent.dto;

import java.time.Instant;
import java.util.List;

public record HiringAgentResponse(
        String runId,
        String scopeLabel,
        String goal,
        String embeddingModel,
        boolean aiSynthesized,
        long totalDurationMs,
        List<AgentStepTrace> trace,
        List<ProposedOutreachDraft> drafts
) {
    public record AgentStepTrace(
            int stepNumber,
            String phase,
            String title,
            String summary,
            long durationMs
    ) {}

    public record ProposedOutreachDraft(
            Long applicationId,
            Long jobId,
            String candidateName,
            String jobTitle,
            int semanticMatchPercent,
            String verdict,
            String strengths,
            String gaps,
            String draftSubject,
            String draftBody
    ) {}

    public record SendConfirmation(
            Long applicationId,
            String candidateName,
            String recipientEmail,
            String subject,
            Instant sentAt
    ) {}
}
