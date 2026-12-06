package com.hiresphere.github;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class GithubDtos {

    private GithubDtos() {}

    public record SyncGithubRequest(
            @NotBlank @Size(max = 120) String username
    ) {}

    public record RepoItem(
            String name,
            String description,
            String language,
            int stars,
            String htmlUrl
    ) {}

    public record GithubProfileResponse(
            Long userId,
            String username,
            String profileUrl,
            String avatarUrl,
            String bio,
            int publicRepos,
            int followers,
            int totalStars,
            List<String> topLanguages,
            List<RepoItem> topRepos,
            Instant syncedAt
    ) {}
}