package com.hiresphere.assessment.dto;

import com.hiresphere.assessment.entity.SkillAssessment;
import com.hiresphere.assessment.entity.SkillAssessmentQuestion;

import java.time.Instant;
import java.util.List;

public record AssessmentResponse(
        Long id,
        String skillTopic,
        String difficulty,
        int totalQuestions,
        Integer correctCount,
        Integer scorePct,
        boolean passed,
        int timeLimitSeconds,
        String status,
        Instant startedAt,
        Instant completedAt,
        List<QuestionView> questions
) {
    public record QuestionView(
            int index,
            String questionText,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String selectedOption,
            String correctOption,
            String explanation
    ) {
        public static QuestionView from(SkillAssessmentQuestion q, boolean revealAnswers) {
            return new QuestionView(
                    q.getQuestionIndex(),
                    q.getQuestionText(),
                    q.getOptionA(),
                    q.getOptionB(),
                    q.getOptionC(),
                    q.getOptionD(),
                    q.getSelectedOption(),
                    revealAnswers ? q.getCorrectOption() : null,
                    revealAnswers ? q.getExplanation() : null
            );
        }
    }

    public static AssessmentResponse from(SkillAssessment a) {
        boolean reveal = "COMPLETED".equals(a.getStatus());
        return new AssessmentResponse(
                a.getId(), a.getSkillTopic(), a.getDifficulty(), a.getTotalQuestions(),
                a.getCorrectCount(), a.getScorePct(), a.isPassed(),
                a.getTimeLimitSeconds(), a.getStatus(), a.getStartedAt(), a.getCompletedAt(),
                a.getQuestions().stream().map(q -> QuestionView.from(q, reveal)).toList()
        );
    }
}