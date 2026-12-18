package com.hiresphere.ai.resume;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.ai.prompt.UntrustedText;
import com.hiresphere.ai.resume.ResumeTextException.Kind;
import com.hiresphere.common.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeProfileParserService {

    private static final String FEATURE = "RESUME_PARSE";
    private static final int MAX_CHARS = 12_000;

    private static final Pattern LINKEDIN_RE = Pattern.compile("(?:https?://)?(?:www\\.)?linkedin\\.com/in/[A-Za-z0-9._-]+/?");
    private static final Pattern GITHUB_RE = Pattern.compile("(?:https?://)?(?:www\\.)?github\\.com/[A-Za-z0-9._-]+/?");

    private static final String SYSTEM_PROMPT = """
            You are a precise resume parser for a hiring platform.
            Extract structured profile data strictly from the provided resume text.
            Rules:
            - Never invent companies, degrees, dates, or projects that are not explicitly in the text.
            - Put paid jobs, internships, and employment roles ONLY in `experiences`.
            - Put ALL personal, academic, capstone, hackathon, and open-source projects (under headings like Projects, Personal Projects, Technical Projects, Academic Projects, Key Projects, Selected Projects) in `projects` — NEVER skip them or leave `projects` empty if the resume describes any built software/system/project.
            - For each project, extract its exact `name`, a concise 1-2 sentence `description`, comma-separated `techStack` (e.g. "Java 21, Spring Boot, React, PostgreSQL"), and `projectUrl` if present.
            - If a field is missing, return an empty string "" or empty list [].
            - For dates use YYYY-MM format when month is present, or YYYY-01 when only year is given.
            """;

    private static final Map<String, Object> SCHEMA = buildSchema();

    private final ResumeSource source;
    private final PdfResumeTextExtractor pdfExtractor;
    private final StructuredAi structuredAi;

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParsedExperience(
            String company, String title, String location,
            String startDate, String endDate, String description) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParsedEducation(
            String institution, String degree, String fieldOfStudy,
            Integer startYear, Integer endYear) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParsedProject(
            @JsonAlias({"title", "projectName"}) String name,
            String description,
            @JsonAlias({"technologies", "skills", "tech_stack"}) String techStack,
            @JsonAlias({"url", "repoUrl", "githubUrl", "link"}) String projectUrl) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParsedPayload(
            String headline, String summary, String location,
            List<String> skills,
            List<ParsedExperience> experiences,
            List<ParsedEducation> educations,
            List<ParsedProject> projects) {}

    public record ParsedResumeResponse(
            String fileName,
            int piiRedactedCount,
            String headline,
            String summary,
            String location,
            String linkedinUrl,
            String githubUrl,
            List<String> skills,
            List<ParsedExperience> experiences,
            List<ParsedEducation> educations,
            List<ParsedProject> projects) {}

    public ParsedResumeResponse parse(Long userId) {
        ResumeFile file = source.read(userId)
                .orElseThrow(() -> new ResumeTextException(Kind.NO_RESUME, "Upload a PDF resume first"));

        ExtractedText extracted = pdfExtractor.extract(file.bytes());
        String rawText = extracted.text();

        // extract public profile links locally before PII redaction strips contact info
        String linkedinUrl = findLink(LINKEDIN_RE, rawText);
        String githubUrl = findLink(GITHUB_RE, rawText);

        PiiRedactor.Result clean = PiiRedactor.redact(rawText);
        UntrustedText.Wrapped wrapped = UntrustedText.wrap("RESUME", clean.text(), MAX_CHARS);
        if (wrapped.text().isBlank()) {
            throw new BadRequestException("Resume PDF has no readable text");
        }

        String userPrompt = "Parse this candidate resume into the JSON schema, making sure to extract all skills, experiences, educations, and projects:\n\n" + wrapped.block();

        // nothing is saved here — frontend shows a review modal so the user confirms changes
        StructuredAi.Structured<ParsedPayload> result = AiCallContext.with(FEATURE, userId, () ->
                structuredAi.ask(SYSTEM_PROMPT, userPrompt, SCHEMA, ParsedPayload.class));

        ParsedPayload p = result.value();
        List<ParsedProject> cleanedProjects = safeList(p.projects()).stream()
                .filter(pr -> pr != null && pr.name() != null && !pr.name().isBlank())
                .map(pr -> new ParsedProject(
                        cleanStr(pr.name()),
                        cleanStr(pr.description()),
                        cleanStr(pr.techStack()),
                        cleanStr(pr.projectUrl())
                ))
                .toList();

        log.info("Parsed resume for user {}: {} skills, {} exp, {} edu, {} projects ({} PII removed)",
                userId, safeList(p.skills()).size(), safeList(p.experiences()).size(),
                safeList(p.educations()).size(), cleanedProjects.size(), clean.total());

        return new ParsedResumeResponse(
                file.name(),
                clean.total(),
                cleanStr(p.headline()),
                cleanStr(p.summary()),
                cleanStr(p.location()),
                linkedinUrl,
                githubUrl,
                safeList(p.skills()),
                safeList(p.experiences()),
                safeList(p.educations()),
                cleanedProjects
        );
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Map<String, Object>> expProps = new LinkedHashMap<>();
        expProps.put("company", JsonSchemas.string("Employer or company name for jobs/internships only"));
        expProps.put("title", JsonSchemas.string("Job title or internship role"));
        expProps.put("location", JsonSchemas.string("City or Remote, empty if unknown"));
        expProps.put("startDate", JsonSchemas.string("Start date as YYYY-MM"));
        expProps.put("endDate", JsonSchemas.string("End date as YYYY-MM, or empty if current"));
        expProps.put("description", JsonSchemas.string("Concise 1-2 sentence summary of impact"));

        Map<String, Map<String, Object>> eduProps = new LinkedHashMap<>();
        eduProps.put("institution", JsonSchemas.string("University or college name"));
        eduProps.put("degree", JsonSchemas.string("Degree e.g. B.Tech, B.Sc, MCA"));
        eduProps.put("fieldOfStudy", JsonSchemas.string("Major e.g. Computer Science"));
        eduProps.put("startYear", JsonSchemas.integer("4-digit start year, 0 if unknown"));
        eduProps.put("endYear", JsonSchemas.integer("4-digit graduation year, 0 if unknown"));

        Map<String, Map<String, Object>> projProps = new LinkedHashMap<>();
        projProps.put("name", JsonSchemas.string("Project title or application name"));
        projProps.put("description", JsonSchemas.string("1-2 sentence summary of what the project does and key impact"));
        projProps.put("techStack", JsonSchemas.string("Comma-separated technologies, frameworks, and tools used"));
        projProps.put("projectUrl", JsonSchemas.string("GitHub repo or live demo URL if mentioned, else empty"));

        Map<String, Map<String, Object>> root = new LinkedHashMap<>();
        root.put("headline", JsonSchemas.string("Short professional headline under 120 chars"));
        root.put("summary", JsonSchemas.string("2-3 sentence professional bio"));
        root.put("location", JsonSchemas.string("City/country if mentioned, else empty"));
        root.put("skills", JsonSchemas.array(JsonSchemas.string("Technical skill"), 25));
        root.put("experiences", JsonSchemas.array(JsonSchemas.object(expProps), 6));
        root.put("educations", JsonSchemas.array(JsonSchemas.object(eduProps), 4));
        root.put("projects", JsonSchemas.array(JsonSchemas.object(projProps), 6));
        return JsonSchemas.object(root);
    }

    private String findLink(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        if (!m.find()) return "";
        String url = m.group().trim();
        return url.startsWith("http") ? url : "https://" + url;
    }

    private String cleanStr(String s) {
        return s == null ? "" : s.trim();
    }

    private <T> List<T> safeList(List<T> list) {
        return list == null ? List.of() : list;
    }
}