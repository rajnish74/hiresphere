package com.hiresphere.github;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class GithubSyncService {

    private final CandidateGithubProfileRepository repository;
    private final JsonMapper jsonMapper;
    private final RestClient restClient = RestClient.create();

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GhUser(
            String login,
            String html_url,
            String avatar_url,
            String bio,
            int public_repos,
            int followers
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record GhRepo(
            String name,
            String description,
            String language,
            int stargazers_count,
            boolean fork,
            String html_url
    ) {}

    @Transactional(readOnly = true)
    public GithubDtos.GithubProfileResponse getProfile(Long userId) {
        return repository.findById(userId)
                .map(this::toResponse)
                .orElse(null);
    }

    @Transactional
    public GithubDtos.GithubProfileResponse sync(Long userId, String rawInput) {
        String username = extractUsername(rawInput);

        GhUser ghUser;
        GhRepo[] ghRepos;
        try {
            ghUser = restClient.get()
                    .uri("https://api.github.com/users/{u}", username)
                    .header(HttpHeaders.USER_AGENT, "HireSphere-App")
                    .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                    .retrieve()
                    .body(GhUser.class);

            ghRepos = restClient.get()
                    .uri("https://api.github.com/users/{u}/repos?sort=updated&per_page=30", username)
                    .header(HttpHeaders.USER_AGENT, "HireSphere-App")
                    .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                    .retrieve()
                    .body(GhRepo[].class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                throw new AppException(HttpStatus.NOT_FOUND, "GitHub user @" + username + " not found");
            }
            throw new AppException(HttpStatus.BAD_GATEWAY, "GitHub API temporarily unavailable");
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Could not reach GitHub API");
        }

        if (ghUser == null || ghUser.login() == null) {
            throw new AppException(HttpStatus.NOT_FOUND, "GitHub user not found");
        }

        List<GhRepo> repos = ghRepos != null ? Arrays.asList(ghRepos) : List.of();
        int totalStars = repos.stream().mapToInt(GhRepo::stargazers_count).sum();

        Map<String, Integer> langFreq = new HashMap<>();
        for (GhRepo r : repos) {
            if (r.language() != null && !r.language().isBlank()) {
                langFreq.merge(r.language().trim(), 1, Integer::sum);
            }
        }
        List<String> topLangs = langFreq.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
                .limit(5)
                .map(Map.Entry::getKey)
                .toList();

        List<GithubDtos.RepoItem> topRepos = repos.stream()
                .filter(r -> !r.fork())
                .sorted(Comparator.comparingInt(GhRepo::stargazers_count).reversed())
                .limit(4)
                .map(r -> new GithubDtos.RepoItem(
                        r.name(),
                        truncate(r.description(), 140),
                        r.language(),
                        r.stargazers_count(),
                        r.html_url()
                ))
                .toList();

        CandidateGithubProfile entity = repository.findById(userId).orElseGet(CandidateGithubProfile::new);
        entity.setUserId(userId);
        entity.setUsername(ghUser.login());
        entity.setProfileUrl(ghUser.html_url() != null ? ghUser.html_url() : "https://github.com/" + ghUser.login());
        entity.setAvatarUrl(ghUser.avatar_url());
        entity.setBio(truncate(ghUser.bio(), 400));
        entity.setPublicRepos(ghUser.public_repos());
        entity.setFollowers(ghUser.followers());
        entity.setTotalStars(totalStars);
        entity.setTopLanguages(String.join(",", topLangs));
        entity.setTopReposJson(jsonMapper.writeValueAsString(topRepos));
        entity.setSyncedAt(Instant.now());

        return toResponse(repository.save(entity));
    }

    @Transactional
    public void disconnect(Long userId) {
        if (repository.existsById(userId)) {
            repository.deleteById(userId);
        }
    }

    private GithubDtos.GithubProfileResponse toResponse(CandidateGithubProfile p) {
        List<String> langs = (p.getTopLanguages() == null || p.getTopLanguages().isBlank())
                ? List.of()
                : Arrays.stream(p.getTopLanguages().split(",")).filter(s -> !s.isBlank()).toList();

        List<GithubDtos.RepoItem> repos = List.of();
        if (p.getTopReposJson() != null && !p.getTopReposJson().isBlank()) {
            try {
                GithubDtos.RepoItem[] parsed = jsonMapper.readValue(p.getTopReposJson(), GithubDtos.RepoItem[].class);
                repos = Arrays.asList(parsed);
            } catch (Exception ignored) {
                repos = List.of();
            }
        }

        return new GithubDtos.GithubProfileResponse(
                p.getUserId(),
                p.getUsername(),
                p.getProfileUrl(),
                p.getAvatarUrl(),
                p.getBio(),
                p.getPublicRepos(),
                p.getFollowers(),
                p.getTotalStars(),
                langs,
                repos,
                p.getSyncedAt()
        );
    }

    private String extractUsername(String raw) {
        String s = raw.trim();
        s = s.replaceFirst("^https?://(www\\.)?github\\.com/", "");
        s = s.replaceFirst("^@", "");
        if (s.contains("/")) s = s.substring(0, s.indexOf('/'));
        if (!s.matches("^[a-zA-Z0-9-]{1,39}$")) {
            throw new BadRequestException("Enter a valid GitHub username (e.g. octocat)");
        }
        return s;
    }

    private String truncate(String s, int max) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }
}