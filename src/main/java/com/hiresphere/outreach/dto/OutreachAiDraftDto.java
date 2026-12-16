package com.hiresphere.outreach.dto;

import java.util.List;

public record OutreachAiDraftDto(
        String suggestedName,
        List<CreateOutreachSequenceRequest.StepInput> steps,
        String source
) {
}