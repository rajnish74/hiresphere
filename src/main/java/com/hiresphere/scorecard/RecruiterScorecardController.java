package com.hiresphere.scorecard;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/recruiter")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class RecruiterScorecardController {

    private final ScorecardService scorecardService;

    @GetMapping("/applications/{applicationId}/scorecards")
    public ApiResponse<ScorecardDtos.ScorecardSummaryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(
                "Interview scorecards loaded",
                scorecardService.getSummary(userId, applicationId)
        );
    }

    @PostMapping("/applications/{applicationId}/scorecards")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ScorecardDtos.ScorecardItem> create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long applicationId,
            @Valid @RequestBody ScorecardDtos.SaveScorecardRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(
                "Scorecard saved",
                scorecardService.create(userId, applicationId, request)
        );
    }

    @PutMapping("/scorecards/{scorecardId}")
    public ApiResponse<ScorecardDtos.ScorecardItem> update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long scorecardId,
            @Valid @RequestBody ScorecardDtos.SaveScorecardRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok(
                "Scorecard updated",
                scorecardService.update(userId, scorecardId, request)
        );
    }

    @DeleteMapping("/scorecards/{scorecardId}")
    public ApiResponse<String> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long scorecardId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        scorecardService.delete(userId, scorecardId);
        return ApiResponse.ok("Scorecard deleted", "OK");
    }
}