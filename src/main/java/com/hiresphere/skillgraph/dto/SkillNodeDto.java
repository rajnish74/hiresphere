package com.hiresphere.skillgraph.dto;

import java.util.List;

public record SkillNodeDto(
        Long id,
        String slug,
        String displayName,
        String category,
        List<String> aliases,
        String description
) {}