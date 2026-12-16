package com.hiresphere.skillgraph.dto;

public record SkillNeighborDto(
        String slug,
        String displayName,
        String category,
        String relationType,
        int weightPercent,
        String direction
) {}