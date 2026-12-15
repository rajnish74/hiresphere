package com.hiresphere.brand.service;

import com.hiresphere.brand.dto.*;
import com.hiresphere.brand.entity.CompanyCareerPage;
import com.hiresphere.brand.repository.CompanyCareerPageRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.entity.JobStatus;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.entity.CompanyStatus;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CareerPageService {

    private static final Set<String> ALLOWED_COLORS = Set.of("indigo", "emerald", "violet", "rose", "amber", "slate");
    private static final Set<String> RESERVED_SLUGS = Set.of("admin", "api", "login", "register", "new", "edit", "public");

    private final CompanyCareerPageRepository pageRepository;
    private final CompanyRepository companyRepository;
    private final JobRepository jobRepository;
    private final CompanyReviewService reviewService;
    private final JsonMapper jsonMapper;

    @Transactional
    public CareerPageDto getOrInitForRecruiter(Long recruiterUserId) {
        Company company = requireCompany(recruiterUserId);
        CompanyCareerPage page = pageRepository.findByCompanyId(company.getId())
                .orElseGet(() -> createDefaultPage(company));
        return toDto(page, company);
    }

    @Transactional
    public CareerPageDto updateForRecruiter(Long recruiterUserId, UpdateCareerPageRequest req) {
        Company company = requireCompany(recruiterUserId);
        CompanyCareerPage page = pageRepository.findByCompanyId(company.getId())
                .orElseGet(() -> createDefaultPage(company));

        String slug = normalizeSlug(req.slug());
        if (slug.length() < 3 || RESERVED_SLUGS.contains(slug)) {
            throw new BadRequestException("Please choose a valid URL slug (at least 3 letters/numbers)");
        }
        if (pageRepository.existsBySlugAndCompanyIdNot(slug, company.getId())) {
            throw new AppException(HttpStatus.CONFLICT, "This career page URL slug is already taken");
        }

        String color = req.accentColor() != null ? req.accentColor().trim().toLowerCase(Locale.ROOT) : "indigo";
        if (!ALLOWED_COLORS.contains(color)) {
            color = "indigo";
        }

        page.update(
                slug,
                trimOrNull(req.tagline()),
                color,
                trimOrNull(req.cultureSummary()),
                writeList(req.perks()),
                writeList(req.techStack()),
                writeList(req.hiringSteps()),
                req.published()
        );
        return toDto(pageRepository.save(page), company);
    }

    @Transactional(readOnly = true)
    public PublicCareerPageResponse getPublicBySlug(String rawSlug, Long viewerUserId) {
        String slug = normalizeSlug(rawSlug);
        CompanyCareerPage page = pageRepository.findBySlugAndPublishedTrue(slug)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Career page not found"));
        Company company = companyRepository.findById(page.getCompanyId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Company not found"));

        List<PublicCareerJobDto> openJobs = jobRepository
                .findByCompanyIdAndStatus(company.getId(), JobStatus.PUBLISHED, PageRequest.of(0, 50))
                .getContent()
                .stream()
                .filter(j -> !j.isHidden())
                .map(this::toPublicJob)
                .toList();

        List<CompanyReviewDto> reviews = reviewService.listForCompany(company.getId(), viewerUserId);
        ReviewSummaryDto summary = reviewService.summarize(reviews);

        return new PublicCareerPageResponse(toDto(page, company), openJobs, summary, reviews);
    }

    @Transactional(readOnly = true)
    public String findPublishedSlugForCompany(Long companyId) {
        return pageRepository.findByCompanyId(companyId)
                .filter(CompanyCareerPage::isPublished)
                .map(CompanyCareerPage::getSlug)
                .orElse(null);
    }

    private CompanyCareerPage createDefaultPage(Company company) {
        String base = normalizeSlug(company.getName());
        if (base.length() < 3 || RESERVED_SLUGS.contains(base)) {
            base = "company-" + company.getId();
        }
        String slug = pageRepository.existsBySlug(base) ? base + "-" + company.getId() : base;

        List<String> defaultPerks = List.of("Flexible Work Mode", "Health Insurance", "Learning & Upskilling Budget");
        List<String> defaultSteps = List.of(
                "Application & Resume Review",
                "Technical & Problem-Solving Round",
                "System Design / Hiring Manager Chat",
                "Offer & Onboarding"
        );
        String defaultTagline = "Build impactful products with " + company.getName();
        String defaultCulture = company.getDescription() != null && !company.getDescription().isBlank()
                ? company.getDescription()
                : "We are a builder-first team focused on craftsmanship, ownership, and fast iteration.";

        return pageRepository.save(new CompanyCareerPage(
                company.getId(),
                slug,
                defaultTagline,
                "indigo",
                defaultCulture,
                writeList(defaultPerks),
                writeList(List.of()),
                writeList(defaultSteps),
                false
        ));
    }

    private CareerPageDto toDto(CompanyCareerPage page, Company company) {
        return new CareerPageDto(
                page.getId(),
                company.getId(),
                company.getName(),
                company.getIndustry(),
                company.getLocation(),
                company.getWebsite(),
                company.getVerificationStatus() == CompanyStatus.APPROVED,
                page.getSlug(),
                page.getTagline(),
                page.getAccentColor(),
                page.getCultureSummary(),
                readList(page.getPerksJson()),
                readList(page.getTechStackJson()),
                readList(page.getHiringStepsJson()),
                page.isPublished(),
                page.getUpdatedAt()
        );
    }

    private PublicCareerJobDto toPublicJob(Job j) {
        return new PublicCareerJobDto(
                j.getId(),
                j.getTitle(),
                j.getLocation(),
                j.getJobType() != null ? j.getJobType().name() : null,
                j.getWorkMode() != null ? j.getWorkMode().name() : null,
                j.getSalaryMin(),
                j.getSalaryMax(),
                j.getCurrency(),
                j.getSalaryPeriod() != null ? j.getSalaryPeriod().name() : "YEAR",
                j.getPublishedAt()
        );
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Company profile not found"));
    }

    private String normalizeSlug(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return cleaned.length() > 80 ? cleaned.substring(0, 80) : cleaned;
    }

    private String trimOrNull(String value) {
        return (value != null && !value.isBlank()) ? value.trim() : null;
    }

    private String writeList(List<String> items) {
        List<String> clean = items == null ? List.of() : items.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
        return jsonMapper.writeValueAsString(clean);
    }

    private List<String> readList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            String[] items = jsonMapper.readValue(json, String[].class);
            return items != null ? List.of(items) : List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }
}