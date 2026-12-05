package com.hiresphere.resumescan.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.cache.AiResultCache;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.metrics.AiMetrics;
import com.hiresphere.ai.prompt.PromptTemplate;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.ai.resume.ExtractedText;
import com.hiresphere.ai.resume.PdfResumeTextExtractor;
import com.hiresphere.ai.resume.PiiRedactor;
import com.hiresphere.ai.resume.ResumeFile;
import com.hiresphere.ai.resume.ResumeSource;
import com.hiresphere.ai.resume.ResumeTextException;
import com.hiresphere.ai.usage.AiUsageStore;
import com.hiresphere.ai.usage.UsageEntry;
import com.hiresphere.ai.usage.UsageLog;
import com.hiresphere.ai.usage.UsageStatus;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.job.dto.JobRef;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.resumescan.dto.ResumeAtsScanResponse;
import com.hiresphere.resumescan.dto.ResumeAtsScanResponse.PillarScore;
import com.hiresphere.resumescan.dto.ResumeAtsScanResponse.RewriteSuggestion;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeAtsScanService {

    public static final String FEATURE = "RESUME_ATS_REVIEW";

    private static final List<String> ACTION_VERBS = List.of(
            "built", "designed", "developed", "engineered", "implemented", "optimized",
            "reduced", "improved", "architected", "led", "launched", "automated",
            "migrated", "scaled", "integrated", "created", "delivered", "refactored"
    );

    private static final Pattern METRIC_PATTERN = Pattern.compile("\\b\\d+(\\.\\d+)?(%|x|\\+|k|m|ms|s)\\b",
            Pattern.CASE_INSENSITIVE);

    private static final Map<String, Object> SCHEMA = buildSchema();

    private final ResumeSource resumeSource;
    private final PdfResumeTextExtractor pdfExtractor;
    private final JobQueryService jobQueryService;
    private final StructuredAi ai;
    private final AiResultCache cache;
    private final AiUsageStore usage;
    private final AiMetrics metrics;

    public ResumeAtsScanResponse scanProfileResume(Long userId, Long targetJobId, boolean consent) {
        requireConsent(consent);
        ResumeFile file = resumeSource.read(userId)
                .orElseThrow(() -> new BadRequestException(
                        "No resume uploaded on your profile yet. Upload a PDF first or use direct PDF scan."));
        return analyze(userId, file.name(), file.bytes(), targetJobId);
    }

    public ResumeAtsScanResponse scanUploadedPdf(Long userId, MultipartFile file, Long targetJobId, boolean consent) {
        requireConsent(consent);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please select a PDF resume to scan.");
        }
        String name = file.getOriginalFilename() != null ? file.getOriginalFilename() : "resume.pdf";
        if (!name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new BadRequestException("Only PDF resumes are supported.");
        }
        try {
            return analyze(userId, name, file.getBytes(), targetJobId);
        } catch (IOException e) {
            throw new BadRequestException("Could not read uploaded PDF file.");
        }
    }

    private ResumeAtsScanResponse analyze(Long userId, String fileName, byte[] pdfBytes, Long targetJobId) {
        ExtractedText extracted;
        try {
            extracted = pdfExtractor.extract(pdfBytes);
        } catch (ResumeTextException e) {
            throw new BadRequestException("Could not extract readable text from PDF (" + e.getKind() + ").");
        }

        PiiRedactor.Result redacted = PiiRedactor.redact(extracted.text());
        DeterministicReport report = scoreResume(extracted, redacted, targetJobId);
        String factSheet = buildFactSheet(report, redacted.text());

        return AiCallContext.with(FEATURE, userId, () -> callAi(fileName, extracted, redacted, report, factSheet));
    }

    private ResumeAtsScanResponse callAi(String fileName, ExtractedText extracted, PiiRedactor.Result redacted,
                                         DeterministicReport report, String factSheet) {
        String system = PromptTemplate.load("resume-ats-review.system").render(Map.of());
        PromptTemplate userTemplate = PromptTemplate.load("resume-ats-review.user");
        UntrustedText.Wrapped facts = UntrustedText.wrap("RESUME_DATA", factSheet, 10_000);
        String key = AiResultCache.keyOf("resume-ats-review", system,
                userTemplate.render(Map.of("facts", facts.text())), SCHEMA.toString());

        try {
            AiResultCache.Lookup<AiReviewAnswer> lookup = cache.get(key, () -> {
                String prompt = userTemplate.render(Map.of("facts", facts.block()));
                AiReviewAnswer ans = ai.ask(system, prompt, SCHEMA, AiReviewAnswer.class).value();
                if (ans == null || ans.summary() == null || ans.summary().isBlank()) {
                    throw new AiException(AiException.Kind.INVALID_OUTPUT, "Empty ATS review returned");
                }
                return ans;
            });

            if (lookup.hit()) {
                AiCallContext.Context ctx = AiCallContext.current();
                UsageLog.quietly(usage, new UsageEntry(ctx.userId(), ctx.feature(), null,
                        UsageStatus.CACHED, null, 0, 0, 0, 0));
                metrics.cached(ctx.feature());
            }

            AiReviewAnswer ans = lookup.value();
            return new ResumeAtsScanResponse(
                    fileName, extracted.totalPages(), report.wordCount(),
                    report.overallScore(), report.grade(), report.pillars(),
                    report.matchedKeywords(), report.missingKeywords(), report.targetJobTitle(),
                    ans.summary().trim(),
                    safeList(ans.strengths()),
                    safeList(ans.criticalIssues()),
                    safeList(ans.rewriteSuggestions()),
                    redacted.total(),
                    "AI", lookup.hit(), null
            );
        } catch (AiException e) {
            log.warn("Resume ATS review fell back to template: {}", e.getKind());
            return fallbackResponse(fileName, extracted, redacted, report, e.getKind().name());
        }
    }

    private DeterministicReport scoreResume(ExtractedText extracted, PiiRedactor.Result redacted, Long targetJobId) {
        String raw = extracted.text();
        String lower = raw.toLowerCase(Locale.ROOT);
        int wordCount = raw.isBlank() ? 0 : raw.trim().split("\\s+").length;

        // 1. Contact & Links (15 pts)
        int contact = 0;
        if (redacted.emails() > 0) contact += 5;
        if (redacted.phones() > 0) contact += 5;
        if (redacted.links() > 0) contact += 5;

        // 2. Standard ATS Sections (20 pts)
        int sections = 0;
        if (containsAny(lower, "experience", "employment", "work history", "internship")) sections += 6;
        if (containsAny(lower, "project", "projects")) sections += 5;
        if (containsAny(lower, "skill", "technologies", "tech stack")) sections += 5;
        if (containsAny(lower, "education", "university", "b.tech", "bachelor", "degree")) sections += 4;

        // 3. Action Verbs & Impact Metrics (35 pts)
        long verbHits = ACTION_VERBS.stream()
                .filter(v -> Pattern.compile("\\b" + v + "\\b", Pattern.CASE_INSENSITIVE).matcher(lower).find())
                .count();
        int verbPts = verbHits >= 4 ? 17 : verbHits >= 2 ? 10 : verbHits >= 1 ? 5 : 0;

        Matcher m = METRIC_PATTERN.matcher(raw);
        int metricHits = 0;
        while (m.find() && metricHits < 5) metricHits++;
        int metricPts = metricHits >= 3 ? 18 : metricHits == 2 ? 12 : metricHits == 1 ? 6 : 0;
        int impact = verbPts + metricPts;

        // 4. Length & 1-2 Page Balance (15 pts)
        int balance = 0;
        if (extracted.totalPages() <= 2) balance += 8;
        else balance += 3;
        if (wordCount >= 200 && wordCount <= 900) balance += 7;
        else if (wordCount >= 120) balance += 4;

        // 5. Readability & Structure (15 pts)
        int structure = extracted.textCapped() ? 8 : 15;

        int baseScore = contact + sections + impact + balance + structure;

        List<PillarScore> pillars = List.of(
                new PillarScore("Contact & Links", contact, 15),
                new PillarScore("ATS Sections", sections, 20),
                new PillarScore("Action Verbs & Metrics", impact, 35),
                new PillarScore("Length & Pages", balance, 15),
                new PillarScore("Parser Readability", structure, 15)
        );

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        String targetJobTitle = null;
        int overall = baseScore;

        if (targetJobId != null) {
            JobRef jobRef = jobQueryService.getPublicJob(targetJobId);
            targetJobTitle = jobRef.title();
            Map<String, String> jobSkills = jobQueryService.jobSkillMap(targetJobId);
            for (String skill : jobSkills.values()) {
                if (lower.contains(skill.toLowerCase(Locale.ROOT))) {
                    matched.add(skill);
                } else {
                    missing.add(skill);
                }
            }
            if (!jobSkills.isEmpty()) {
                int jobScore = (int) Math.round(((double) matched.size() / jobSkills.size()) * 100);
                overall = (int) Math.round(jobScore * 0.6 + baseScore * 0.4);
            }
        }

        String grade = overall >= 80 ? "Strong" : overall >= 55 ? "Good" : "Needs Work";
        return new DeterministicReport(wordCount, overall, grade, pillars, matched, missing, targetJobTitle);
    }

    private String buildFactSheet(DeterministicReport report, String redactedText) {
        StringBuilder sb = new StringBuilder();
        sb.append("Deterministic ATS Score: ").append(report.overallScore()).append("/100 (")
                .append(report.grade()).append(")\n");
        sb.append("Word count: ").append(report.wordCount()).append('\n');
        if (report.targetJobTitle() != null) {
            sb.append("Target Role: ").append(report.targetJobTitle()).append('\n');
            sb.append("Matched Job Skills: ")
                    .append(report.matchedKeywords().isEmpty() ? "None" : String.join(", ", report.matchedKeywords()))
                    .append('\n');
            sb.append("Missing Job Skills: ")
                    .append(report.missingKeywords().isEmpty() ? "None" : String.join(", ", report.missingKeywords()))
                    .append('\n');
        }
        sb.append("\nPII-Redacted Resume Text:\n");
        sb.append(redactedText.length() > 7500 ? redactedText.substring(0, 7500) : redactedText);
        return sb.toString();
    }

    private ResumeAtsScanResponse fallbackResponse(String fileName, ExtractedText extracted, PiiRedactor.Result redacted,
                                                   DeterministicReport report, String reason) {
        List<String> strengths = new ArrayList<>();
        List<String> issues = new ArrayList<>();
        for (PillarScore p : report.pillars()) {
            double ratio = (double) p.score() / p.max();
            if (ratio >= 0.75) {
                strengths.add(p.label() + " looks solid (" + p.score() + "/" + p.max() + ").");
            } else {
                issues.add("Improve " + p.label() + " (currently " + p.score() + "/" + p.max() + ").");
            }
        }
        if (!report.missingKeywords().isEmpty()) {
            issues.add("Missing target job keywords: " + String.join(", ", report.missingKeywords().stream().limit(5).toList()) + ".");
        }

        List<RewriteSuggestion> suggestions = List.of(
                new RewriteSuggestion("Experience & Projects",
                        "Bullets may lack measurable impact.",
                        "Start each bullet with a strong action verb and add a concrete metric (e.g., latency %, users, or time saved)."),
                new RewriteSuggestion("Skills",
                        "ATS parsers look for exact technical keywords.",
                        "Group core technologies clearly under a dedicated Technical Skills section matching your target role.")
        );

        return new ResumeAtsScanResponse(
                fileName, extracted.totalPages(), report.wordCount(),
                report.overallScore(), report.grade(), report.pillars(),
                report.matchedKeywords(), report.missingKeywords(), report.targetJobTitle(),
                "Your resume scored " + report.overallScore() + "/100 on ATS structure and keyword coverage. Focus on the highlighted gaps below to strengthen recruiter readability.",
                strengths, issues, suggestions,
                redacted.total(), "TEMPLATE", false, reason
        );
    }

    private static void requireConsent(boolean consent) {
        if (!consent) {
            throw new BadRequestException("Please confirm consent before scanning your resume PDF.");
        }
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static <T> List<T> safeList(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Map<String, Object>> rewriteProps = new LinkedHashMap<>();
        rewriteProps.put("section", JsonSchemas.string("Resume section name"));
        rewriteProps.put("issue", JsonSchemas.string("Short description of the weakness"));
        rewriteProps.put("suggestion", JsonSchemas.string("Concrete rewrite or improvement advice"));

        Map<String, Map<String, Object>> root = new LinkedHashMap<>();
        root.put("summary", JsonSchemas.string("Two short sentences assessing ATS readiness"));
        root.put("strengths", JsonSchemas.array(JsonSchemas.string("One short strength"), 3));
        root.put("criticalIssues", JsonSchemas.array(JsonSchemas.string("One specific issue hurting ATS"), 4));
        root.put("rewriteSuggestions", JsonSchemas.array(JsonSchemas.object(rewriteProps), 3));
        return JsonSchemas.object(root);
    }

    private record DeterministicReport(
            int wordCount,
            int overallScore,
            String grade,
            List<PillarScore> pillars,
            List<String> matchedKeywords,
            List<String> missingKeywords,
            String targetJobTitle
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record AiReviewAnswer(
            String summary,
            List<String> strengths,
            List<String> criticalIssues,
            List<RewriteSuggestion> rewriteSuggestions
    ) {
    }
}