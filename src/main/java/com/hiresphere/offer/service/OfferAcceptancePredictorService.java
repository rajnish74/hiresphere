package com.hiresphere.offer.service;

import com.hiresphere.ai.AiCallContext;
import com.hiresphere.ai.AiException;
import com.hiresphere.ai.json.JsonSchemas;
import com.hiresphere.ai.json.StructuredAi;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.offer.entity.JobOffer;
import com.hiresphere.offer.repository.JobOfferRepository;
import com.hiresphere.offer.dto.OfferPredictionRequest;
import com.hiresphere.offer.dto.OfferPredictionResponse;
import com.hiresphere.offer.dto.OfferPredictionResponse.FactorBreakdown;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class OfferAcceptancePredictorService {

    private static final String FEATURE = "OFFER_ACCEPTANCE_PREDICTOR";
    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)");

    private static final String SYSTEM_PROMPT = """
            You are a Senior Recruiting Strategist helping a recruiter close a candidate offer.
            Given objective scoring signals (never invent numbers or private data), provide 3 concrete, actionable closing steps.
            Keep each recommendation crisp (1-2 sentences max).
            """;

    private static final Map<String, Object> SCHEMA = buildSchema();

    private final CompanyRepository companyRepository;
    private final JobApplicationRepository applicationRepository;
    private final JobRepository jobRepository;
    private final JobOfferRepository offerRepository;
    private final JdbcTemplate jdbcTemplate;
    private final StructuredAi structuredAi;

    @Transactional(readOnly = true)
    public OfferPredictionResponse predict(Long recruiterUserId, Long applicationId, OfferPredictionRequest req) {
        Company company = companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new BadRequestException("Company profile required."));

        JobApplication app = applicationRepository.findByIdAndCompanyId(applicationId, company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));

        Job job = jobRepository.findById(app.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        Optional<JobOffer> existingOffer = offerRepository.findByApplicationId(app.getId());

        Double bandMinLpa = toLpa(job.getSalaryMin());
        Double bandMaxLpa = toLpa(job.getSalaryMax());
        Double expectedLpa = toLpa(app.getExpectedSalary());

        double proposedCtcLpa = resolveProposedCtcLpa(req, existingOffer, bandMinLpa, bandMaxLpa, expectedLpa);
        String workMode = resolveWorkMode(req, job);
        int expiryDays = resolveExpiryDays(req, existingOffer);

        long daysInProcess = Math.max(0, Duration.between(app.getCreatedAt(), Instant.now()).toDays());
        int competingActiveCount = queryCompetingActiveCount(app.getCandidateUserId(), company.getId());
        Double companyRating = queryCompanyAverageRating(company.getId());

        List<FactorBreakdown> factors = new ArrayList<>();
        factors.add(scoreCompensation(proposedCtcLpa, expectedLpa, bandMinLpa, bandMaxLpa));
        factors.add(scoreVelocity(daysInProcess));
        factors.add(scoreCompetingDemand(competingActiveCount));
        factors.add(scoreTermsAndWorkMode(workMode, expiryDays));
        factors.add(scoreEmployerBrand(companyRating));

        int total = Math.max(10, Math.min(98, factors.stream().mapToInt(FactorBreakdown::score).sum()));
        String riskBand = total >= 75 ? "HIGH_CONFIDENCE" : total >= 50 ? "MODERATE" : "AT_RISK";

        boolean wantAi = req == null || req.includeAiPlaybook() == null || req.includeAiPlaybook();
        ClosingAdvice advice = wantAi
                ? generateClosingTips(recruiterUserId, app, total, riskBand, factors)
                : new ClosingAdvice(deterministicTips(factors, riskBand), "RULES");

        return new OfferPredictionResponse(
                app.getId(),
                app.getCandidateName(),
                app.getJobTitle(),
                total,
                riskBand,
                round1(proposedCtcLpa),
                expectedLpa != null ? round1(expectedLpa) : null,
                bandMinLpa != null ? round1(bandMinLpa) : null,
                bandMaxLpa != null ? round1(bandMaxLpa) : null,
                workMode,
                expiryDays,
                factors,
                advice.tips(),
                advice.source()
        );
    }

    private FactorBreakdown scoreCompensation(double proposedLpa, Double expectedLpa, Double minLpa, Double maxLpa) {
        int score;
        String detail;
        if (expectedLpa != null && expectedLpa > 0) {
            double ratio = proposedLpa / expectedLpa;
            if (ratio >= 1.05) {
                score = 35;
                detail = String.format("₹%.1fL exceeds candidate expectation (₹%.1fL)", proposedLpa, expectedLpa);
            } else if (ratio >= 0.98) {
                score = 30;
                detail = String.format("₹%.1fL aligns closely with expectation (₹%.1fL)", proposedLpa, expectedLpa);
            } else if (ratio >= 0.90) {
                score = 22;
                detail = String.format("₹%.1fL is slightly below expectation (₹%.1fL)", proposedLpa, expectedLpa);
            } else {
                score = 12;
                detail = String.format("₹%.1fL trails candidate expectation (₹%.1fL) by >10%%", proposedLpa, expectedLpa);
            }
        } else if (minLpa != null && maxLpa != null && maxLpa > minLpa) {
            double pct = (proposedLpa - minLpa) / (maxLpa - minLpa);
            score = (int) Math.round(16 + Math.max(0, Math.min(1.0, pct)) * 19);
            detail = String.format("₹%.1fL sits at %.0f%% of role band (₹%.1fL–₹%.1fL)",
                    proposedLpa, Math.max(0, Math.min(100, pct * 100)), minLpa, maxLpa);
        } else {
            score = 25;
            detail = String.format("₹%.1fL proposed (no salary band benchmark set)", proposedLpa);
        }
        String status = score >= 28 ? "POSITIVE" : score >= 20 ? "NEUTRAL" : "RISK";
        return new FactorBreakdown("COMPENSATION", "Compensation Fit", score, 35, status, detail);
    }

    private FactorBreakdown scoreVelocity(long daysInProcess) {
        int score;
        String detail;
        if (daysInProcess <= 10) {
            score = 20;
            detail = daysInProcess + " days from application — fast, high-momentum process";
        } else if (daysInProcess <= 21) {
            score = 15;
            detail = daysInProcess + " days in process — healthy hiring pace";
        } else if (daysInProcess <= 35) {
            score = 10;
            detail = daysInProcess + " days in process — candidate momentum may be cooling";
        } else {
            score = 5;
            detail = daysInProcess + " days in process — high drop-off risk from long cycle";
        }
        String status = score >= 15 ? "POSITIVE" : score >= 10 ? "NEUTRAL" : "RISK";
        return new FactorBreakdown("VELOCITY", "Hiring Velocity", score, 20, status, detail);
    }

    private FactorBreakdown scoreCompetingDemand(int competingCount) {
        int score;
        String detail;
        if (competingCount == 0) {
            score = 20;
            detail = "No competing late-stage processes detected on platform";
        } else if (competingCount == 1) {
            score = 14;
            detail = "Moderate market demand (1 other active late-stage process)";
        } else if (competingCount == 2) {
            score = 9;
            detail = "High competition (2 other active late-stage processes)";
        } else {
            score = 5;
            detail = "Very high competition (3+ active late-stage processes)";
        }
        String status = score >= 15 ? "POSITIVE" : score >= 10 ? "NEUTRAL" : "RISK";
        return new FactorBreakdown("COMPETITION", "Competing Demand", score, 20, status, detail);
    }

    private FactorBreakdown scoreTermsAndWorkMode(String workMode, int expiryDays) {
        int modePts = switch (workMode.toUpperCase()) {
            case "REMOTE" -> 10;
            case "HYBRID" -> 8;
            default -> 5;
        };
        int expiryPts = (expiryDays >= 5 && expiryDays <= 10) ? 5 : (expiryDays >= 3 && expiryDays <= 14) ? 3 : 1;
        int score = modePts + expiryPts;
        String detail = workMode + " setup with " + expiryDays + "-day offer decision window";
        String status = score >= 12 ? "POSITIVE" : score >= 8 ? "NEUTRAL" : "RISK";
        return new FactorBreakdown("TERMS", "Work Mode & Offer Terms", score, 15, status, detail);
    }

    private FactorBreakdown scoreEmployerBrand(Double avgRating) {
        if (avgRating == null) {
            return new FactorBreakdown("BRAND", "Employer Reputation", 6, 10, "NEUTRAL",
                    "No verified company reviews yet — share your Career Page link");
        }
        int score = (int) Math.round(Math.max(2, Math.min(10, avgRating * 2.0)));
        String status = avgRating >= 4.0 ? "POSITIVE" : avgRating >= 3.2 ? "NEUTRAL" : "RISK";
        String detail = String.format("%.1f / 5.0 verified company review rating", avgRating);
        return new FactorBreakdown("BRAND", "Employer Reputation", score, 10, status, detail);
    }

    private ClosingAdvice generateClosingTips(Long recruiterId, JobApplication app, int prob, String band,
                                              List<FactorBreakdown> factors) {
        StringBuilder sb = new StringBuilder();
        sb.append("Role: ").append(app.getJobTitle())
                .append("\nPredicted Acceptance: ").append(prob).append("% (").append(band).append(")\nSignals:\n");
        for (FactorBreakdown f : factors) {
            sb.append("- ").append(f.label()).append(": ")
                    .append(f.score()).append("/").append(f.maxScore())
                    .append(" (").append(f.detail()).append(")\n");
        }

        try {
            AiPlaybook payload = AiCallContext.with(
                    FEATURE,
                    recruiterId,
                    () -> structuredAi.ask(SYSTEM_PROMPT, sb.toString(), SCHEMA, AiPlaybook.class).value()
            );
            if (payload != null && payload.closingTips() != null && !payload.closingTips().isEmpty()) {
                return new ClosingAdvice(payload.closingTips().stream().limit(3).toList(), "AI");
            }
        } catch (AiException ex) {
            log.warn("Offer predictor AI playbook fell back: {}", ex.getKind());
        }
        return new ClosingAdvice(deterministicTips(factors, band), "RULES");
    }

    private List<String> deterministicTips(List<FactorBreakdown> factors, String riskBand) {
        List<String> tips = new ArrayList<>();
        for (FactorBreakdown f : factors) {
            if ("RISK".equals(f.status())) {
                switch (f.key()) {
                    case "COMPENSATION" -> tips.add("Consider closing the compensation gap with a sign-on bonus or equity refresh.");
                    case "VELOCITY" -> tips.add("Schedule a quick 15-minute Hiring Manager call within 24 hours to re-ignite momentum.");
                    case "COMPETITION" -> tips.add("Candidate has active competing processes — highlight role ownership and growth trajectory early.");
                    case "TERMS" -> tips.add("Offer a 5–7 day decision window and clarify hybrid/remote flexibility upfront.");
                    case "BRAND" -> tips.add("Share your branded Career Page and connect the candidate with a peer engineer.");
                    default -> { }
                }
            }
        }
        if (tips.isEmpty()) {
            tips.add("Strong " + riskBand.toLowerCase().replace('_', ' ') + " signal — walk through total compensation and Day-1 roadmap live on a short call.");
            tips.add("Follow up 48 hours before offer expiry to answer any remaining questions from the candidate.");
        }
        return tips.stream().limit(3).toList();
    }

    private int queryCompetingActiveCount(Long candidateUserId, Long currentCompanyId) {
        try {
            Integer count = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM applications
                     WHERE candidate_user_id = ?
                       AND company_id <> ?
                       AND status IN ('SHORTLISTED', 'INTERVIEW', 'OFFER')
                       AND deleted = false
                    """,
                    Integer.class,
                    candidateUserId,
                    currentCompanyId
            );
            return count == null ? 0 : count;
        } catch (Exception e) {
            return 0;
        }
    }

    private Double queryCompanyAverageRating(Long companyId) {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT AVG(overall_rating) FROM company_reviews WHERE company_id = ?",
                    Double.class,
                    companyId
            );
        } catch (Exception e) {
            return null;
        }
    }

    private double resolveProposedCtcLpa(OfferPredictionRequest req, Optional<JobOffer> offer,
                                         Double minLpa, Double maxLpa, Double expectedLpa) {
        if (req != null && req.proposedCtcLpa() != null && req.proposedCtcLpa() > 0) {
            return req.proposedCtcLpa();
        }
        if (offer.isPresent()) {
            Double parsed = parseCtcToLpa(offer.get().getOfferedCtc());
            if (parsed != null && parsed > 0) return parsed;
        }
        if (minLpa != null && maxLpa != null) return (minLpa + maxLpa) / 2.0;
        if (expectedLpa != null && expectedLpa > 0) return expectedLpa;
        return 12.0;
    }

    private String resolveWorkMode(OfferPredictionRequest req, Job job) {
        if (req != null && req.workMode() != null && !req.workMode().isBlank()) {
            return req.workMode().trim().toUpperCase();
        }
        return job.getWorkMode() != null ? job.getWorkMode().name() : "HYBRID";
    }

    private int resolveExpiryDays(OfferPredictionRequest req, Optional<JobOffer> offer) {
        if (req != null && req.expiryDays() != null && req.expiryDays() > 0) {
            return Math.min(30, req.expiryDays());
        }
        if (offer.isPresent() && offer.get().getExpiresAt() != null) {
            long days = ChronoUnit.DAYS.between(LocalDate.now(), offer.get().getExpiresAt());
            return (int) Math.max(1, Math.min(30, days));
        }
        return 7;
    }

    private Double toLpa(BigDecimal raw) {
        if (raw == null || raw.doubleValue() <= 0) return null;
        double v = raw.doubleValue();
        return v >= 100000 ? v / 100000.0 : v;
    }

    private Double parseCtcToLpa(String text) {
        if (text == null || text.isBlank()) return null;
        Matcher m = NUMBER_PATTERN.matcher(text.replace(",", ""));
        if (!m.find()) return null;
        double val = Double.parseDouble(m.group(1));
        return val >= 100000 ? val / 100000.0 : val;
    }

    private double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static Map<String, Object> buildSchema() {
        Map<String, Map<String, Object>> root = new LinkedHashMap<>();
        root.put("closingTips", JsonSchemas.array(JsonSchemas.string("Actionable closing tip for the recruiter"), 3));
        return JsonSchemas.object(root);
    }

    private record AiPlaybook(List<String> closingTips) {
    }

    private record ClosingAdvice(List<String> tips, String source) {
    }
}