package com.hiresphere.semantic.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.semantic.dto.SemanticJobResult;
import com.hiresphere.semantic.service.SemanticJobSearchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Semantic Job Search", description = "Vector embedding + hybrid lexical job search")
@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
public class SemanticSearchController {

    private final SemanticJobSearchService semanticJobSearchService;

    @Operation(summary = "Hybrid semantic + keyword job search using Gemini vector embeddings")
    @GetMapping("/semantic-search")
    public ApiResponse<List<SemanticJobResult>> semanticSearch(
            @RequestParam String q,
            @RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.ok(semanticJobSearchService.search(q, limit));
    }
}