package com.hiresphere.recommendation.service;

import com.hiresphere.candidate.entity.CandidateProfile;
import com.hiresphere.candidate.repository.CandidateProfileRepository;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.job.entity.WorkMode;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.observability.HireSphereMetrics;
import com.hiresphere.recommendation.dto.RecommendationFeedResponse;
import com.hiresphere.recommendation.dto.RecommendedJobDto;
import com.hiresphere.skill.entity.Skill;
import com.hiresphere.skillgraph.dto.GraphSkillMatchResponse;
import com.hiresphere.skillgraph.service.SkillGraphService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
public class HybridRecommendationService {

    private static final Duration CACHE_TTL = Duration.ofMinutes(5);

    private final CandidateProfileRepository profileRepo;
    private final JobRepository jobRepo;
    private final SkillGraphService skillGraphService;
    private final JdbcTemplate jdbcTemplate;
    private final HireSphereMetrics metrics;
    private final JsonMapper jsonMapper;
    private final ObjectProvider<StringRedisTemplate> redisProvider;

    public HybridRecommendationService(
            CandidateProfileRepository profileRepo,
            JobRepository jobRepo,
            SkillGraphService skillGraphService,
            JdbcTemplate jdbcTemplate,
            HireSphereMetrics metrics,
            JsonMapper jsonMapper,
            ObjectProvider<StringRedisTemplate> redisProvider) {
        this.profileRepo = profileRepo;
        this.jobRepo = jobRepo;
        this.skillGraphService = skillGraphService;
        this.jdbcTemplate = jdbcTemplate;
        this.metrics = metrics;
        this.jsonMapper = jsonMapper;
        this.redisProvider = redisProvider;
    }

    @Transactional(readOnly = true)
    public RecommendationFeedResponse recommendForCandidate(Long candidateUserId, boolean forceRefresh) {
        long startNs = System.nanoTime();
        String cacheKey = "hiresphere:rec:v2:user:" + candidateUserId;
        StringRedisTemplate redis = redisProvider.getIfAvailable();

        if (!forceRefresh && redis != null) {
            try {
                String cached = redis.opsForValue().get(cacheKey);
                if (cached != null && !cached.isBlank()) {
                    RecommendationFeedResponse hit = jsonMapper.readValue(cached, RecommendationFeedResponse.class);
                    metrics.recordRecommendationCache(true);
                    long elapsedMs = Math.max(1, (System.nanoTime() - startNs) / 1_000_000);
                    return new RecommendationFeedResponse("REDIS_HIT", elapsedMs, hit.candidatesEvaluatedJobs(), hit.recommendations());
                }
            } catch (Exception e) {
                log.debug("Recommendation cache read skipped: {}", e.getMessage());
            }
        }

        metrics.recordRecommendationCache(false);

        CandidateProfile profile = profileRepo.findByUserId(candidateUserId).orElse(null);
        List<String> candidateSkills = profile == null
                ? List.of()
                : profile.getSkills().stream().map(Skill::getName).toList();

        Set<Long> appliedJobIds = new HashSet<>(jdbcTemplate.queryForList(
                "SELECT job_id FROM applications WHERE candidate_user_id = ?", Long.class, candidateUserId));
        Set<Long> savedJobIds = new HashSet<>(jdbcTemplate.queryForList(
                "SELECT job_id FROM saved_jobs WHERE candidate_user_id = ?", Long.class, candidateUserId));

        List<Job> publishedJobs = jobRepo.findAll().stream()
                .filter(j -> j.getStatus() == JobStatus.PUBLISHED && !j.isDeleted() && !j.isHidden())
                .toList();

        Set<String> savedInterestSkills = new HashSet<>();
        for (Job j : publishedJobs) {
            if (savedJobIds.contains(j.getId())) {
                j.getSkills().forEach(s -> savedInterestSkills.add(s.getName().toLowerCase(Locale.ROOT)));
            }
        }

        // Prefer unapplied jobs; if candidate already applied to all open jobs, still show top matches
        List<Job> pool = publishedJobs.stream()
                .filter(j -> !appliedJobIds.contains(j.getId()))
                .toList();
        if (pool.isEmpty()) {
            pool = publishedJobs;
        }

        Map<Long, String> companyNames = loadCompanyNames();
        List<RecommendedJobDto> scored = new ArrayList<>();

        for (Job job : pool) {
            List<String> jobSkills = job.getSkills().stream().map(Skill::getName).toList();
            GraphSkillMatchResponse graph = candidateSkills.isEmpty() || jobSkills.isEmpty()
                    ? new GraphSkillMatchResponse(0, 50, 0, 0, 0, jobSkills.size(), List.of(), List.of())
                    : skillGraphService.analyzeMatch(candidateSkills, jobSkills);

            int skillPart = (int) Math.round(graph.graphScore() * 0.50);
            int modePart = job.getWorkMode() == WorkMode.REMOTE ? 25
                    : (job.getWorkMode() == WorkMode.HYBRID ? 20 : 15);

            boolean matchesSavedInterest = jobSkills.stream()
                    .anyMatch(s -> savedInterestSkills.contains(s.toLowerCase(Locale.ROOT)));
            int behaviorPart = savedJobIds.contains(job.getId()) ? 15 : (matchesSavedInterest ? 12 : 6);

            long ageDays = job.getPublishedAt() == null
                    ? 14
                    : Math.max(0, ChronoUnit.DAYS.between(job.getPublishedAt(), Instant.now()));
            int freshnessPart = ageDays <= 7 ? 10 : (ageDays <= 21 ? 6 : 3);

            int hybridScore = Math.min(100, skillPart + modePart + behaviorPart + freshnessPart);

            List<String> reasons = new ArrayList<>();
            if (appliedJobIds.contains(job.getId())) {
                reasons.add("Already applied");
            }
            if (graph.scoreLift() > 0) {
                reasons.add("+" + graph.scoreLift() + "% transferable skill lift");
            } else if (graph.graphScore() >= 70) {
                reasons.add("Strong skill match (" + graph.graphScore() + "%)");
            }
            if (job.getWorkMode() == WorkMode.REMOTE) {
                reasons.add("Remote-friendly");
            }
            if (matchesSavedInterest) {
                reasons.add("Matches your saved roles");
            }
            if (ageDays <= 7) {
                reasons.add("Freshly posted");
            }
            if (reasons.isEmpty()) {
                reasons.add("Open verified role");
            }

            scored.add(new RecommendedJobDto(
                    job.getId(),
                    job.getTitle(),
                    companyNames.getOrDefault(job.getCompanyId(), "Verified Employer"),
                    job.getLocation(),
                    job.getWorkMode() == null ? "ONSITE" : job.getWorkMode().name(),
                    job.getSalaryMin(),
                    job.getSalaryMax(),
                    hybridScore,
                    graph.graphScore(),
                    graph.scoreLift(),
                    reasons.stream().limit(3).toList()
            ));
        }

        List<RecommendedJobDto> top = scored.stream()
                .sorted(Comparator.comparingInt(RecommendedJobDto::hybridScore).reversed())
                .limit(6)
                .toList();

        long elapsedMs = Math.max(1, (System.nanoTime() - startNs) / 1_000_000);
        RecommendationFeedResponse response = new RecommendationFeedResponse("COMPUTED", elapsedMs, pool.size(), top);

        if (redis != null) {
            try {
                redis.opsForValue().set(cacheKey, jsonMapper.writeValueAsString(response), CACHE_TTL);
            } catch (Exception e) {
                log.debug("Recommendation cache write skipped: {}", e.getMessage());
            }
        }
        return response;
    }

    private Map<Long, String> loadCompanyNames() {
        Map<Long, String> map = new HashMap<>();
        jdbcTemplate.query("SELECT id, name FROM companies", rs -> {
            map.put(rs.getLong("id"), rs.getString("name"));
        });
        return map;
    }
}