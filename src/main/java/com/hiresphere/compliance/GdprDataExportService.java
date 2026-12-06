package com.hiresphere.compliance;

import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.candidate.repository.CandidateProfileRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.github.CandidateGithubProfileRepository;
import com.hiresphere.jobalert.JobAlertRepository;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GdprDataExportService {

    private final UserRepository userRepository;
    private final CandidateProfileRepository profileRepository;
    private final JobApplicationRepository applicationRepository;
    private final JobAlertRepository jobAlertRepository;
    private final CandidateGithubProfileRepository githubRepository;
    private final JsonMapper jsonMapper;

    @Transactional(readOnly = true)
    public byte[] exportMyDataJson(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User account not found"));

        Map<String, Object> bundle = new LinkedHashMap<>();
        bundle.put("exportedAt", Instant.now().toString());
        bundle.put("platform", "HireSphere");

        Map<String, Object> account = new LinkedHashMap<>();
        account.put("id", user.getId());
        account.put("fullName", user.getFullName());
        account.put("email", user.getEmail());
        account.put("role", user.getRole().name());
        account.put("phone", user.getPhone());
        account.put("emailVerified", user.isEmailVerified());
        account.put("createdAt", user.getCreatedAt());
        account.put("lastLoginAt", user.getLastLoginAt());
        bundle.put("account", account);

        profileRepository.findByUserId(userId).ifPresent(p -> {
            Map<String, Object> profile = new LinkedHashMap<>();
            profile.put("headline", p.getHeadline());
            profile.put("location", p.getLocation());
            profile.put("summary", p.getSummary());
            profile.put("linkedinUrl", p.getLinkedinUrl());
            profile.put("githubUrl", p.getGithubUrl());
            profile.put("portfolioUrl", p.getPortfolioUrl());
            profile.put("skills", p.getSkills().stream().map(s -> s.getName()).toList());
            bundle.put("candidateProfile", profile);
        });

        var apps = applicationRepository.findByCandidateUserId(userId, PageRequest.of(0, 200))
                .getContent()
                .stream()
                .map(a -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("applicationId", a.getId());
                    row.put("jobTitle", a.getJobTitle());
                    row.put("companyName", a.getCompanyName());
                    row.put("status", a.getStatus().name());
                    row.put("appliedAt", a.getCreatedAt());
                    return row;
                })
                .toList();
        bundle.put("applications", apps);

        var alerts = jobAlertRepository.findAllByCandidateUserIdOrderByCreatedAtDesc(userId)
                .stream()
                .map(a -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("alertName", a.getAlertName());
                    row.put("keywords", a.getKeywords());
                    row.put("location", a.getLocation());
                    row.put("workMode", a.getWorkMode());
                    row.put("active", a.isActive());
                    return row;
                })
                .toList();
        bundle.put("savedJobAlerts", alerts);

        githubRepository.findById(userId).ifPresent(gh -> {
            Map<String, Object> ghMap = new LinkedHashMap<>();
            ghMap.put("username", gh.getUsername());
            ghMap.put("profileUrl", gh.getProfileUrl());
            ghMap.put("publicRepos", gh.getPublicRepos());
            ghMap.put("totalStars", gh.getTotalStars());
            ghMap.put("syncedAt", gh.getSyncedAt());
            bundle.put("githubSync", ghMap);
        });

        String pretty = jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(bundle);
        return pretty.getBytes(StandardCharsets.UTF_8);
    }
}