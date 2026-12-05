package com.hiresphere.semantic.service;

import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.semantic.dto.SemanticJobResult;
import com.hiresphere.semantic.entity.JobEmbedding;
import com.hiresphere.semantic.repository.JobEmbeddingRepository;
import com.hiresphere.semantic.service.GeminiEmbeddingClient.EmbeddingVector;
import com.hiresphere.skill.entity.Skill;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SemanticJobSearchService {

    private final EntityManager em;
    private final JobEmbeddingRepository embeddingRepository;
    private final GeminiEmbeddingClient embeddingClient;
    private final CompanyService companyService;

    @Transactional
    public List<SemanticJobResult> search(String query, int limit) {
        String cleanQuery = query == null ? "" : query.trim();
        if (cleanQuery.length() < 2) {
            return List.of();
        }
        int cappedLimit = Math.max(1, Math.min(limit, 20));

        List<Job> publishedJobs = em.createQuery(
                        "SELECT DISTINCT j FROM Job j LEFT JOIN FETCH j.skills WHERE j.status = :status",
                        Job.class)
                .setParameter("status", JobStatus.PUBLISHED)
                .getResultList();

        if (publishedJobs.isEmpty()) {
            return List.of();
        }

        EmbeddingVector queryVec = embeddingClient.embed(cleanQuery);
        Map<Long, JobEmbedding> existing = embeddingRepository.findAllById(
                        publishedJobs.stream().map(Job::getId).toList())
                .stream()
                .collect(Collectors.toMap(JobEmbedding::getJobId, e -> e));

        Map<Long, String> companyNames = companyService.getNames(
                publishedJobs.stream().map(Job::getCompanyId).collect(Collectors.toSet()));

        Set<String> queryTokens = tokenize(cleanQuery);
        List<SemanticJobResult> results = new ArrayList<>();

        for (Job job : publishedJobs) {
            List<String> skillNames = job.getSkills().stream()
                    .map(Skill::getName)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();

            String docText = buildJobDocument(job, skillNames);
            String hash = sha256(docText);

            JobEmbedding stored = existing.get(job.getId());
            float[] jobVec;
            String modelName;

            if (stored != null && stored.getContentHash().equals(hash)
                    && stored.getModelName().equals(queryVec.modelName())) {
                jobVec = GeminiEmbeddingClient.deserialize(stored.getVectorCsv());
                modelName = stored.getModelName();
            } else {
                EmbeddingVector fresh = embeddingClient.embed(docText);
                jobVec = fresh.values();
                modelName = fresh.modelName();
                JobEmbedding entity = stored != null ? stored : new JobEmbedding();
                entity.setJobId(job.getId());
                entity.setContentHash(hash);
                entity.setModelName(modelName);
                entity.setVectorCsv(GeminiEmbeddingClient.serialize(jobVec));
                entity.setUpdatedAt(Instant.now());
                embeddingRepository.save(entity);
            }

            double rawCosine = GeminiEmbeddingClient.cosineSimilarity(queryVec.values(), jobVec);
            int semanticPct = (int) Math.round(rawCosine * 100.0);
            int keywordPct = computeKeywordScore(queryTokens, docText);
            int hybridPct = (int) Math.round(semanticPct * 0.65 + keywordPct * 0.35);

            results.add(new SemanticJobResult(
                    job.getId(),
                    job.getTitle(),
                    companyNames.getOrDefault(job.getCompanyId(), "Verified Employer"),
                    job.getLocation() != null ? job.getLocation() : "Remote / Flexible",
                    job.getWorkMode() != null ? job.getWorkMode().name() : "",
                    job.getJobType() != null ? job.getJobType().name() : "",
                    skillNames,
                    semanticPct,
                    keywordPct,
                    hybridPct,
                    modelName
            ));
        }

        return results.stream()
                .sorted(Comparator.comparingInt(SemanticJobResult::hybridScorePct).reversed())
                .limit(cappedLimit)
                .toList();
    }

    private static String buildJobDocument(Job job, List<String> skills) {
        StringBuilder sb = new StringBuilder();
        sb.append(job.getTitle()).append(". ");
        if (!skills.isEmpty()) {
            sb.append("Skills: ").append(String.join(", ", skills)).append(". ");
        }
        if (job.getLocation() != null) {
            sb.append("Location: ").append(job.getLocation()).append(". ");
        }
        if (job.getWorkMode() != null) {
            sb.append("Work mode: ").append(job.getWorkMode().name()).append(". ");
        }
        if (job.getDescription() != null) {
            String desc = job.getDescription().trim();
            sb.append(desc.length() > 1200 ? desc.substring(0, 1200) : desc);
        }
        return sb.toString();
    }

    private static int computeKeywordScore(Set<String> queryTokens, String docText) {
        if (queryTokens.isEmpty()) return 0;
        String lower = docText.toLowerCase(Locale.ROOT);
        long hits = queryTokens.stream().filter(lower::contains).count();
        return (int) Math.round(((double) hits / queryTokens.size()) * 100.0);
    }

    private static Set<String> tokenize(String text) {
        return Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+"))
                .filter(t -> t.length() >= 2)
                .collect(Collectors.toSet());
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}