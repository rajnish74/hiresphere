package com.hiresphere.screening.dto;

import com.hiresphere.screening.entity.JobScreeningQuestion;
import com.hiresphere.screening.entity.JobScreeningTest;

import java.util.List;

public record ScreeningTestResponse(
        Long id,
        Long jobId,
        String title,
        int passCutoffPct,
        int timeLimitMinutes,
        boolean autoShortlist,
        List<QuestionDto> questions
) {
    public record QuestionDto(
            int index,
            String questionText,
            String optionA,
            String optionB,
            String optionC,
            String optionD,
            String correctOption
    ) {
        public static QuestionDto from(JobScreeningQuestion q, boolean includeCorrect) {
            return new QuestionDto(
                    q.getQuestionIndex(), q.getQuestionText(),
                    q.getOptionA(), q.getOptionB(), q.getOptionC(), q.getOptionD(),
                    includeCorrect ? q.getCorrectOption() : null
            );
        }
    }

    public static ScreeningTestResponse from(JobScreeningTest t, boolean includeCorrect) {
        return new ScreeningTestResponse(
                t.getId(), t.getJobId(), t.getTitle(), t.getPassCutoffPct(),
                t.getTimeLimitMinutes(), t.isAutoShortlist(),
                t.getQuestions().stream().map(q -> QuestionDto.from(q, includeCorrect)).toList()
        );
    }
}