package com.hiresphere.github;

import com.hiresphere.common.dto.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/candidates")
@RequiredArgsConstructor
public class GithubSyncController {

    private final GithubSyncService githubSyncService;

    @GetMapping("/me/github")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<GithubDtos.GithubProfileResponse> getMine(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("GitHub profile loaded", githubSyncService.getProfile(userId));
    }

    @PostMapping("/me/github/sync")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<GithubDtos.GithubProfileResponse> syncMine(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody GithubDtos.SyncGithubRequest request
    ) {
        Long userId = Long.parseLong(jwt.getSubject());
        return ApiResponse.ok("GitHub profile synced", githubSyncService.sync(userId, request.username()));
    }

    @DeleteMapping("/me/github")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ApiResponse<String> disconnectMine(@AuthenticationPrincipal Jwt jwt) {
        Long userId = Long.parseLong(jwt.getSubject());
        githubSyncService.disconnect(userId);
        return ApiResponse.ok("GitHub disconnected", "OK");
    }

    @GetMapping("/{candidateUserId}/github")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<GithubDtos.GithubProfileResponse> getForCandidate(@PathVariable Long candidateUserId) {
        return ApiResponse.ok("GitHub profile loaded", githubSyncService.getProfile(candidateUserId));
    }
}