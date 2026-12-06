package com.hiresphere.jobalert;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/candidate/job-alerts")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateJobAlertController {

    private final JobAlertService jobAlertService;

    @GetMapping
    public ApiResponse<JobAlertDtos.JobAlertListResponse> list(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Job alerts loaded", jobAlertService.listMine(userId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<JobAlertDtos.JobAlertItem> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody JobAlertDtos.CreateJobAlertRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Job alert saved", jobAlertService.create(userId, request));
    }

    @PatchMapping("/{alertId}/toggle")
    public ApiResponse<JobAlertDtos.JobAlertItem> toggle(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long alertId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("Job alert updated", jobAlertService.toggle(userId, alertId));
    }

    @DeleteMapping("/{alertId}")
    public ApiResponse<String> delete(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long alertId
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        jobAlertService.delete(userId, alertId);
        return ApiResponse.ok("Job alert deleted", "OK");
    }
}