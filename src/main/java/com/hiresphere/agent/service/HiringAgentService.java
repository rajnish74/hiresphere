package com.hiresphere.agent.service;

import com.hiresphere.agent.dto.ApproveDraftRequest;
import com.hiresphere.agent.dto.HiringAgentResponse;
import com.hiresphere.agent.dto.HiringAgentResponse.AgentStepTrace;
import com.hiresphere.agent.dto.HiringAgentResponse.ProposedOutreachDraft;
import com.hiresphere.agent.dto.HiringAgentResponse.SendConfirmation;
import com.hiresphere.agent.dto.RunHiringAgentRequest;
import com.hiresphere.ai.AiClient;
import com.hiresphere.ai.AiRequest;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.notification.service.EmailService;
import com.hiresphere.rag.service.GeminiEmbeddingService;
import com.hiresphere.rag.service.RecruiterRagService;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.tenant.TenantGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class HiringAgentService {

    private final JdbcTemplate jdbc;
    private final CompanyService companyService;
    private final TenantGuard tenantGuard;
    private final RecruiterRagService ragService;
    private final GeminiEmbeddingService embeddingService;
    private final AiClient aiClient;
    private final EmailService emailService;
    private final JsonMapper jsonMapper;

    private record StoredDoc(Long entityId, Long jobId, String title, String subtitle, String contentText, String embeddingJson) {}
    private record ScoredDoc(StoredDoc doc, int matchPct) {}
    private record CandidateContact(Long applicationId, String candidateName, String email, String jobTitle) {}

    public HiringAgentResponse runWorkflow(Long recruiterUserId, RunHiringAgentRequest req) {
        long startAll = System.currentTimeMillis();
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "HIRING_AGENT");

        int limit = req.maxCandidates() == null ? 3 : Math.max(1, Math.min(5, req.maxCandidates()));
        String goal = (req.goal() != null && !req.goal().isBlank())
                ? req.goal().trim()
                : "Shortlist the strongest candidates, highlight strengths & skill gaps, and draft personalized interview invites.";

        String scopeLabel = "All Active Openings";
        String jobContext = "";
        if (req.jobId() != null) {
            List<String> titles = jdbc.query(
                    "SELECT title || ' — ' || COALESCE(LEFT(description, 400), '') FROM jobs WHERE id = ? AND company_id = ?",
                    (rs, i) -> rs.getString(1), req.jobId(), company.id());
            if (!titles.isEmpty()) {
                jobContext = titles.get(0);
                scopeLabel = jobContext.split(" — ")[0];
            }
        }

        List<AgentStepTrace> trace = new ArrayList<>();

        // STEP 1: RETRIEVE (Bounded tenant-scoped RAG vector search)
        long t1 = System.currentTimeMillis();
        List<StoredDoc> docs = loadDocs(company.id(), req.jobId());
        if (docs.isEmpty()) {
            ragService.syncCompanyApplicants(recruiterUserId);
            docs = loadDocs(company.id(), req.jobId());
        }
        if (docs.isEmpty()) {
            return new HiringAgentResponse(
                    "run-" + UUID.randomUUID().toString().substring(0, 8),
                    scopeLabel, goal, "none", false, System.currentTimeMillis() - startAll,
                    List.of(new AgentStepTrace(1, "RETRIEVE", "RAG Vector Search",
                            "No applicants found for this scope yet.", System.currentTimeMillis() - t1)),
                    List.of()
            );
        }

        String searchQuery = (jobContext.isBlank() ? goal : jobContext + " " + goal);
        var queryEmb = embeddingService.embed(searchQuery);
        List<ScoredDoc> topDocs = docs.stream()
                .map(d -> {
                    double sim = embeddingService.cosineSimilarity(queryEmb.vector(), embeddingService.deserialize(d.embeddingJson()));
                    int pct = (int) Math.round(Math.max(0.0, Math.min(1.0, sim)) * 100);
                    return new ScoredDoc(d, pct);
                })
                .sorted(Comparator.comparingInt(ScoredDoc::matchPct).reversed())
                .limit(limit)
                .toList();

        trace.add(new AgentStepTrace(1, "RETRIEVE", "Tenant-Scoped Vector Retrieval",
                "Scanned " + docs.size() + " PII-redacted applicant vectors using " + queryEmb.modelName()
                        + " and selected top " + topDocs.size() + " matches.",
                System.currentTimeMillis() - t1));

        // STEP 2: EVALUATE & DRAFT (Structured Gemini reasoning)
        long t2 = System.currentTimeMillis();
        StringBuilder ctx = new StringBuilder();
        for (ScoredDoc sd : topDocs) {
            ctx.append("- [Applicant #").append(sd.doc().entityId())
                    .append(" | Match ").append(sd.matchPct()).append("%] ")
                    .append(sd.doc().contentText()).append((char) 10);
        }

        String systemPrompt = "You are HireSphere Hiring Agent for " + company.name() + ". "
                + "Return ONLY valid JSON (no markdown fences) matching: "
                + "with a candidates array where each item has fields: applicationId (number), verdict, strengths, gaps, draftSubject, draftBody. "
                + "Ground strictly in the retrieved applicants below. Do not invent skills or contact info.";
        String userPrompt = "Hiring Goal: " + goal + ((char) 10)
                + "Target Role Context: " + (jobContext.isBlank() ? "All company roles" : jobContext) + ((char) 10)
                + "Retrieved Applicants:" + ((char) 10) + ctx;

        boolean aiOk = false;
        Map<Long, JsonNode> aiByAppId = new HashMap<>();
        try {
            String raw = aiClient.generate(AiRequest.text(systemPrompt, userPrompt)).text();
            String cleaned = stripJsonFences(raw);
            JsonNode root = jsonMapper.readTree(cleaned);
            JsonNode arr = root.has("candidates") ? root.get("candidates") : root;
            if (arr != null && arr.isArray()) {
                for (JsonNode n : arr) {
                    if (n.has("applicationId")) {
                        aiByAppId.put(n.get("applicationId").asLong(), n);
                    }
                }
                aiOk = !aiByAppId.isEmpty();
            }
        } catch (Exception e) {
            log.warn("Hiring Agent structured JSON fallback: {}", e.getMessage());
        }

        trace.add(new AgentStepTrace(2, "EVALUATE", "Grounded Candidate Evaluation",
                aiOk ? "Evaluated " + topDocs.size() + " shortlisted applicants with Gemini structured reasoning."
                        : "Applied deterministic semantic ranking fallback for " + topDocs.size() + " applicants.",
                System.currentTimeMillis() - t2));

        // STEP 3: PROPOSE ACTIONS (Strict tenant-allowlist validation + Human-in-the-Loop gate)
        long t3 = System.currentTimeMillis();
        List<ProposedOutreachDraft> drafts = new ArrayList<>();
        for (ScoredDoc sd : topDocs) {
            StoredDoc d = sd.doc();
            JsonNode n = aiByAppId.get(d.entityId());
            String roleTitle = d.subtitle() != null ? d.subtitle().split(" · ")[0] : scopeLabel;
            String verdict = textOr(n, "verdict", sd.matchPct() >= 65 ? "Strong Fit" : "Good Potential");
            String strengths = textOr(n, "strengths", "Matched semantically (" + sd.matchPct() + "%) with role requirements.");
            String gaps = textOr(n, "gaps", "Verify hands-on system depth during technical interview.");
            String subj = textOr(n, "draftSubject", "Interview Invitation: " + roleTitle + " at " + company.name());
            String body = textOr(n, "draftBody",
                    "Hi " + d.title() + "," + (char) 10 + (char) 10
                            + "We reviewed your application for " + roleTitle + " at " + company.name()
                            + " and were impressed by your background. We would love to schedule a brief technical conversation this week."
                            + (char) 10 + (char) 10 + "Best regards," + (char) 10 + company.name() + " Hiring Team");

            drafts.add(new ProposedOutreachDraft(
                    d.entityId(), d.jobId(), d.title(), roleTitle, sd.matchPct(),
                    verdict, strengths, gaps, subj, body));
        }

        trace.add(new AgentStepTrace(3, "PROPOSE_ACTIONS", "Human-in-the-Loop Approval Gate",
                "Prepared " + drafts.size() + " editable outreach draft(s). Zero emails sent — awaiting recruiter approval.",
                System.currentTimeMillis() - t3));

        return new HiringAgentResponse(
                "run-" + UUID.randomUUID().toString().substring(0, 8),
                scopeLabel, goal, queryEmb.modelName(), aiOk,
                System.currentTimeMillis() - startAll, trace, drafts);
    }

    @Transactional(readOnly = true)
    public SendConfirmation approveAndSend(Long recruiterUserId, ApproveDraftRequest req) {
        var company = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(company.id(), "HIRING_AGENT");

        String sql = "SELECT a.id, u.full_name, u.email, j.title "
                + "FROM applications a "
                + "JOIN jobs j ON j.id = a.job_id "
                + "JOIN users u ON u.id = a.candidate_user_id "
                + "WHERE a.id = ? AND j.company_id = ? AND a.deleted = false";

        List<CandidateContact> contacts = jdbc.query(sql, (rs, i) -> new CandidateContact(
                rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)),
                req.applicationId(), company.id());

        if (contacts.isEmpty()) {
            throw new AppException(HttpStatus.NOT_FOUND, "Applicant not found in your company workspace");
        }

        CandidateContact c = contacts.get(0);
        String bodyHtml = esc(req.body().trim()).replace(String.valueOf((char) 10), "<br/>");
        String html = "<div style='font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;max-width:560px;margin:0 auto;border:1px solid #e2e8f0;border-radius:14px;overflow:hidden;'>"
                + "<div style='background:#0f172a;padding:18px 22px;color:#ffffff;'>"
                + "<div style='font-size:13px;font-weight:800;'>" + esc(company.name()) + " · <span style='color:#818cf8;'>HireSphere</span></div>"
                + "<h2 style='margin:8px 0 0;font-size:18px;font-weight:800;'>" + esc(req.subject().trim()) + "</h2>"
                + "</div>"
                + "<div style='padding:22px;font-size:14px;color:#334155;line-height:1.65;'>" + bodyHtml + "</div>"
                + "<div style='background:#f8fafc;border-top:1px solid #e2e8f0;padding:12px 22px;font-size:11px;color:#64748b;'>"
                + "Reviewed &amp; approved by " + esc(company.name()) + " via HireSphere ATS.</div></div>";

        try {
            emailService.sendRawHtml(c.email(), req.subject().trim(), html, "hiring-agent-outreach");
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_GATEWAY, "Failed to send outreach email: " + e.getMessage());
        }

        return new SendConfirmation(c.applicationId(), c.candidateName(), c.email(), req.subject().trim(), Instant.now());
    }

    private List<StoredDoc> loadDocs(Long companyId, Long jobId) {
        String baseSql = "SELECT r.entity_id, r.job_id, r.title, r.subtitle, r.content_text, r.embedding_json "
                + "FROM rag_documents r "
                + "JOIN applications a ON a.id = r.entity_id "
                + "WHERE r.company_id = ? AND r.entity_type = 'APPLICATION' "
                + "AND a.deleted = false AND a.status NOT IN ('HIRED', 'REJECTED', 'WITHDRAWN') ORDER BY r.updated_at DESC LIMIT 100";
        if (jobId != null) {
            return jdbc.query(baseSql + " AND r.job_id = ?",
                    (rs, i) -> new StoredDoc(rs.getLong(1), rs.getObject(2) != null ? rs.getLong(2) : null,
                            rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6)),
                    companyId, jobId);
        }
        return jdbc.query(baseSql,
                (rs, i) -> new StoredDoc(rs.getLong(1), rs.getObject(2) != null ? rs.getLong(2) : null,
                        rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6)),
                companyId);
    }

    private static String stripJsonFences(String raw) {
        if (raw == null) return "{}";
        String s = raw.trim();
        if (s.startsWith("```")) {
            int nl = s.indexOf((char) 10);
            if (nl > 0) s = s.substring(nl + 1);
            if (s.endsWith("```")) s = s.substring(0, s.length() - 3);
        }
        return s.trim();
    }

    private static String textOr(JsonNode node, String field, String fallback) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return fallback;
        JsonNode child = node.get(field);
        if (child.isArray()) {
            List<String> parts = new ArrayList<>();
            for (JsonNode item : child) {
                String t = item.asText("").trim();
                if (!t.isEmpty()) parts.add(t);
            }
            return parts.isEmpty() ? fallback : String.join(" · ", parts);
        }
        String val = child.asText("").trim();
        return val.isEmpty() ? fallback : val;
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
