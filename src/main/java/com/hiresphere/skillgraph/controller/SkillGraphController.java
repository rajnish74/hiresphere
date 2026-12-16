package com.hiresphere.skillgraph.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.skillgraph.dto.GraphSkillMatchRequest;
import com.hiresphere.skillgraph.dto.GraphSkillMatchResponse;
import com.hiresphere.skillgraph.dto.SkillGraphExploreResponse;
import com.hiresphere.skillgraph.service.SkillGraphService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Skill Graph", description = "Skill ontology exploration and graph-weighted skill matching")
@RestController
@RequiredArgsConstructor
public class SkillGraphController {

    private final SkillGraphService skillGraphService;

    @Operation(summary = "Explore canonical skill ontology and weighted edges")
    @GetMapping("/api/v1/public/skill-graph/explore")
    public ApiResponse<SkillGraphExploreResponse> explore(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String focusSlug) {
        return ApiResponse.ok(skillGraphService.explore(query, category, focusSlug));
    }

    @Operation(summary = "Analyze naive vs graph-weighted match between two skill sets")
    @PostMapping("/api/v1/skill-graph/analyze")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<GraphSkillMatchResponse> analyze(@Valid @RequestBody GraphSkillMatchRequest request) {
        return ApiResponse.ok(skillGraphService.analyzeMatch(request.candidateSkills(), request.requiredSkills()));
    }

    @Operation(summary = "Graph-weighted skill match for current candidate against a job")
    @GetMapping("/api/v1/candidates/me/skill-graph/jobs/{jobId}")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<GraphSkillMatchResponse> matchMeToJob(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long jobId) {
        return ApiResponse.ok(skillGraphService.matchCandidateToJob(Long.valueOf(jwt.getSubject()), jobId));
    }

    @Operation(summary = "Graph-weighted skill match for a candidate against a job (Recruiter view)")
    @GetMapping("/api/v1/recruiter/jobs/{jobId}/candidates/{candidateUserId}/skill-graph")
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN')")
    public ApiResponse<GraphSkillMatchResponse> matchCandidateForRecruiter(
            @PathVariable Long jobId,
            @PathVariable Long candidateUserId) {
        return ApiResponse.ok(skillGraphService.matchCandidateToJob(candidateUserId, jobId));
    }
}