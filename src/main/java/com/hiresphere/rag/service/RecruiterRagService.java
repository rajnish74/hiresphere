package com.hiresphere.rag.service;

import com.hiresphere.ai.AiClient;
import com.hiresphere.ai.AiRequest;
import com.hiresphere.ai.resume.PiiRedactor;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.tenant.TenantGuard;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruiterRagService {

    private final JdbcTemplate jdbc;
    private final CompanyService companyService;
    private final TenantGuard tenantGuard;
    private final GeminiEmbeddingService embeddingService;
    private final AiClient aiClient;

    public record AskRequest(@NotBlank String question, Integer topK) {}

    public record SyncResult(int indexedApplicants, String embeddingModel) {}

    public record RagStatus(long indexedDocuments, Instant lastIndexedAt) {}

    public record RetrievedApplicant(
            Long applicationId,
            Long jobId,
            String candidateName,
            String jobTitle,
            String snippet,
            int similarityPercent
    ) {}

    public record AskResponse(
            String answer,
            String embeddingModel,
            boolean aiGrounded,
            List<RetrievedApplicant> sources
    ) {}

    private record RawApplicantRow(
            Long applicationId,
            Long jobId,
            String candidateName,
            String jobTitle,
            String status,
            String coverLetter,
            String headline,
            String bio,
            String skillsCsv
    ) {}

    private record StoredDoc(
            Long entityId,
            Long jobId,
            String title,
            String subtitle,
            String contentText,
            String embeddingJson,
            String embeddingModel
    ) {}

    @Transactional(readOnly = true)
    public RagStatus getStatus(Long recruiterUserId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "RECRUITER_RAG");

        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM rag_documents WHERE company_id = ? AND entity_type = 'APPLICATION'",
                Long.class, company.id());
        Timestamp lastTs = jdbc.queryForObject(
                "SELECT MAX(updated_at) FROM rag_documents WHERE company_id = ? AND entity_type = 'APPLICATION'",
                Timestamp.class, company.id());

        return new RagStatus(count == null ? 0L : count, lastTs != null ? lastTs.toInstant() : null);
    }

    public SyncResult syncCompanyApplicants(Long recruiterUserId) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "RECRUITER_RAG");

        List<RawApplicantRow> rows = jdbc.query("""
                SELECT a.id AS app_id,
                       a.job_id,
                       u.full_name AS candidate_name,
                       j.title AS job_title,
                       a.status,
                       COALESCE(a.cover_letter, '') AS cover_letter,
                       COALESCE(cp.headline, '') AS headline,
                       COALESCE(cp.summary, '') AS bio,
                       COALESCE((
                           SELECT string_agg(s.name, ', ')
                           FROM candidate_skills cs
                           JOIN skills s ON s.id = cs.skill_id
                           WHERE cs.candidate_id = cp.id
                       ), '') AS skills_csv
                FROM applications a
                JOIN jobs j ON j.id = a.job_id
                JOIN users u ON u.id = a.candidate_user_id
                LEFT JOIN candidate_profiles cp ON cp.user_id = a.candidate_user_id
                WHERE j.company_id = ? AND a.deleted = false
                ORDER BY a.created_at DESC
                LIMIT 50
                """, (rs, i) -> new RawApplicantRow(
                rs.getLong("app_id"),
                rs.getLong("job_id"),
                rs.getString("candidate_name"),
                rs.getString("job_title"),
                rs.getString("status"),
                rs.getString("cover_letter"),
                rs.getString("headline"),
                rs.getString("bio"),
                rs.getString("skills_csv")
        ), company.id());

        String lastModel = "local-hash-128";
        for (RawApplicantRow r : rows) {
            String rawText = "Applicant #" + r.applicationId() + " (" + r.candidateName() + ") "
                    + "| Role: " + r.jobTitle() + " | Stage: " + r.status() + " "
                    + "| Headline: " + r.headline() + " "
                    + "| Skills: " + r.skillsCsv() + " "
                    + "| Bio: " + r.bio() + " "
                    + "| Cover Letter: " + r.coverLetter();

            String redacted = PiiRedactor.redact(rawText).text();
            var emb = embeddingService.embed(redacted);
            lastModel = emb.modelName();

            jdbc.update("""
                    INSERT INTO rag_documents
                        (company_id, entity_type, entity_id, job_id, title, subtitle, content_text, embedding_json, embedding_model, updated_at)
                    VALUES (?, 'APPLICATION', ?, ?, ?, ?, ?, ?, ?, now())
                    ON CONFLICT (company_id, entity_type, entity_id)
                    DO UPDATE SET
                        job_id = EXCLUDED.job_id,
                        title = EXCLUDED.title,
                        subtitle = EXCLUDED.subtitle,
                        content_text = EXCLUDED.content_text,
                        embedding_json = EXCLUDED.embedding_json,
                        embedding_model = EXCLUDED.embedding_model,
                        updated_at = now()
                    """,
                    company.id(), r.applicationId(), r.jobId(),
                    r.candidateName(), r.jobTitle() + " · " + r.status(),
                    redacted, embeddingService.serialize(emb.vector()), emb.modelName());
        }

        return new SyncResult(rows.size(), lastModel);
    }

    public AskResponse askCopilot(Long recruiterUserId, AskRequest req) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "RECRUITER_RAG");

        List<StoredDoc> docs = loadCompanyDocs(company.id());
        if (docs.isEmpty()) {
            syncCompanyApplicants(recruiterUserId);
            docs = loadCompanyDocs(company.id());
        }
        if (docs.isEmpty()) {
            return new AskResponse(
                    "No candidate applications found yet for your company. Once candidates apply to your openings, the RAG Copilot can search, rank, and compare them here.",
                    "none", false, List.of()
            );
        }

        int k = req.topK() == null ? 5 : Math.max(1, Math.min(10, req.topK()));
        var queryEmb = embeddingService.embed(req.question());

        record Scored(StoredDoc doc, double score) {}
        List<Scored> ranked = docs.stream()
                .map(d -> {
                    double[] vec = embeddingService.deserialize(d.embeddingJson());
                    double sim = embeddingService.cosineSimilarity(queryEmb.vector(), vec);
                    return new Scored(d, sim);
                })
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(k)
                .toList();

        List<RetrievedApplicant> sources = ranked.stream()
                .map(s -> new RetrievedApplicant(
                        s.doc().entityId(),
                        s.doc().jobId(),
                        s.doc().title(),
                        s.doc().subtitle(),
                        truncate(s.doc().contentText(), 220),
                        (int) Math.round(Math.max(0.0, Math.min(1.0, s.score())) * 100)
                ))
                .toList();

        StringBuilder context = new StringBuilder();
        for (Scored s : ranked) {
            context.append("- [Applicant #").append(s.doc().entityId())
                    .append(" | Match ").append(Math.round(Math.max(0.0, s.score()) * 100)).append("%] ")
                    .append(s.doc().contentText()).append("\n");
        }

        String systemPrompt = """
                You are HireSphere's Recruiter RAG Copilot.
                Answer the recruiter's question strictly using ONLY the retrieved applicant profiles provided below.
                Always cite applicants using [Applicant #ID] format. Highlight concrete skills, strengths, and gaps.
                Do not invent skills or experience not present in the context. Keep the answer concise and structured.
                """;
        String userPrompt = "Recruiter Question: " + req.question().trim()
                + "\n\nRetrieved Applicant Context:\n" + context;

        try {
            var aiRes = aiClient.generate(AiRequest.text(systemPrompt, userPrompt));
            return new AskResponse(aiRes.text(), queryEmb.modelName(), true, sources);
        } catch (Exception e) {
            log.warn("RAG Copilot AI synthesis fallback: {}", e.getMessage());
            StringBuilder fallback = new StringBuilder("Top matching applicants retrieved via semantic vector search:\n");
            for (RetrievedApplicant src : sources) {
                fallback.append("• [Applicant #").append(src.applicationId()).append("] ")
                        .append(src.candidateName()).append(" (").append(src.jobTitle())
                        .append(") — ").append(src.similarityPercent()).append("% semantic match\n");
            }
            return new AskResponse(fallback.toString(), queryEmb.modelName(), false, sources);
        }
    }

    private List<StoredDoc> loadCompanyDocs(Long companyId) {
        return jdbc.query("""
                SELECT entity_id, job_id, title, subtitle, content_text, embedding_json, embedding_model
                FROM rag_documents
                WHERE company_id = ? AND entity_type = 'APPLICATION'
                ORDER BY updated_at DESC LIMIT 100
                """, (rs, i) -> new StoredDoc(
                rs.getLong("entity_id"),
                rs.getObject("job_id") != null ? rs.getLong("job_id") : null,
                rs.getString("title"),
                rs.getString("subtitle"),
                rs.getString("content_text"),
                rs.getString("embedding_json"),
                rs.getString("embedding_model")
        ), companyId);
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }
}
