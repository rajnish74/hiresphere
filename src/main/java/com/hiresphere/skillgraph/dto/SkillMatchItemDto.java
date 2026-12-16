package com.hiresphere.skillgraph.dto;

public record SkillMatchItemDto(
        String requiredSkill,
        String canonicalName,
        String category,
        String matchType,
        int credit,
        String matchedVia,
        String explanation,
        String bridgeHint
) {}