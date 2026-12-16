package com.hiresphere.skillgraph.dto;

import java.util.List;

public record GraphSkillMatchResponse(
        int naiveScore,
        int graphScore,
        int scoreLift,
        int exactCount,
        int inferredCount,
        int missingCount,
        List<SkillMatchItemDto> items,
        List<String> recommendedNextSkills
) {}