package com.hiresphere.mockinterview.dto;

import com.hiresphere.mockinterview.entity.MockInterviewSession;
import com.hiresphere.mockinterview.entity.MockInterviewTurn;

import java.time.Instant;
import java.util.List;

public record MockInterviewSessionResponse(
        Long id,
        Long jobId,
        String roleTitle,
        String difficulty,
        String status,
        Integer overallScore,
        Integer technicalScore,
        Integer clarityScore,
        Integer communicationScore,
        String finalSummary,
        Instant createdAt,
        Instant completedAt,
        List<TurnResponse> turns
) {
    public record TurnResponse(
            int turnNumber,
            String topic,
            String question,
            String candidateAnswer,
            Integer score,
            String feedback,
            String idealAnswerHint,
            Instant answeredAt
    ) {
        public static TurnResponse from(MockInterviewTurn t) {
            return new TurnResponse(
                    t.getTurnNumber(), t.getTopic(), t.getQuestion(),
                    t.getCandidateAnswer(), t.getScore(), t.getFeedback(),
                    t.getIdealAnswerHint(), t.getAnsweredAt()
            );
        }
    }

    public static MockInterviewSessionResponse from(MockInterviewSession s) {
        return new MockInterviewSessionResponse(
                s.getId(), s.getJobId(), s.getRoleTitle(), s.getDifficulty(),
                s.getStatus(), s.getOverallScore(), s.getTechnicalScore(),
                s.getClarityScore(), s.getCommunicationScore(), s.getFinalSummary(),
                s.getCreatedAt(), s.getCompletedAt(),
                s.getTurns().stream().map(TurnResponse::from).toList()
        );
    }
}