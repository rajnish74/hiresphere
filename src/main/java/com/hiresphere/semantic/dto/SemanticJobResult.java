package com.hiresphere.semantic.dto;

import java.util.List;

public record SemanticJobResult(
        Long jobId,
        String title,
        String companyName,
        String location,
        String workMode,
        String jobType,
        List<String> skills,
        int semanticScorePct,
        int keywordScorePct,
        int hybridScorePct,
        String embeddingModel
) {
}