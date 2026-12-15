package com.hiresphere.brand.service;

import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.brand.dto.AiCareerPageDraftDto;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CareerPageAiService {

    private final StructuredAi structuredAi;
    private final CompanyRepository companyRepository;

    @Transactional(readOnly = true)
    public AiCareerPageDraftDto generateDraft(Long recruiterUserId) {
        Company company = companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Company profile not found"));

        String system = """
                You are an employer branding specialist helping a tech company craft an authentic, concise career page.
                Avoid clichés and buzzwords. Return strictly valid JSON matching the schema.
                """;

        String prompt = """
                Draft a branded career page for this company:
                - Name: %s
                - Industry: %s
                - Location: %s
                - About: %s

                Provide:
                - tagline (max 140 chars, punchy)
                - cultureSummary (2-3 crisp sentences about engineering/team culture)
                - perks (5-6 realistic perks, short labels)
                - techStack (5-7 likely modern technologies for their domain)
                - hiringSteps (4 clear interview stages)
                """.formatted(
                company.getName(),
                company.getIndustry() != null ? company.getIndustry() : "Technology",
                company.getLocation() != null ? company.getLocation() : "India / Remote",
                company.getDescription() != null ? company.getDescription() : "Growing technology company"
        );

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", Map.of(
                "tagline", Map.of("type", "string"),
                "cultureSummary", Map.of("type", "string"),
                "perks", Map.of("type", "array", "items", Map.of("type", "string")),
                "techStack", Map.of("type", "array", "items", Map.of("type", "string")),
                "hiringSteps", Map.of("type", "array", "items", Map.of("type", "string"))
        ));
        schema.put("required", List.of("tagline", "cultureSummary", "perks", "techStack", "hiringSteps"));

        return AiCallContext.with("CAREER_PAGE_DRAFT", recruiterUserId, () ->
                structuredAi.ask(system, prompt, schema, AiCareerPageDraftDto.class).value()
        );
    }
}