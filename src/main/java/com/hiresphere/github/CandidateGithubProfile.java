package com.hiresphere.github;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "candidate_github_profiles")
@Getter
@Setter
@NoArgsConstructor
public class CandidateGithubProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "username", nullable = false, length = 80)
    private String username;

    @Column(name = "profile_url", nullable = false, length = 255)
    private String profileUrl;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "bio", length = 400)
    private String bio;

    @Column(name = "public_repos", nullable = false)
    private int publicRepos;

    @Column(name = "followers", nullable = false)
    private int followers;

    @Column(name = "total_stars", nullable = false)
    private int totalStars;

    @Column(name = "top_languages", length = 255)
    private String topLanguages;

    @Column(name = "top_repos_json", columnDefinition = "TEXT")
    private String topReposJson;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt = Instant.now();
}