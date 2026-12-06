package com.hiresphere.summary;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.candidate.ai.AiReviewConsent;
import com.hiresphere.candidate.repository.ExperiencePeriodRepository;
import com.hiresphere.candidate.service.CandidateProfileService;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.match.ExperienceYears;
import com.hiresphere.match.JobFacts;
import com.hiresphere.recruiter.dto.CompanySummary;
import com.hiresphere.recruiter.entity.CompanyStatus;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.user.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;


@Component
public class DbApplicantSource implements ApplicantSource {

    private final CompanyService companyService;
    private final UserService userService;
    private final JobApplicationRepository applications;
    private final JobCriteriaRepository criteria;
    private final JobQueryService jobQueryService;
    private final CandidateProfileService profiles;
    private final ExperiencePeriodRepository experience;
    private final AiReviewConsent consent;
    private final Clock clock;

    @Autowired
    public DbApplicantSource(CompanyService companyService, UserService userService,
                             JobApplicationRepository applications, JobCriteriaRepository criteria,
                             JobQueryService jobQueryService, CandidateProfileService profiles,
                             ExperiencePeriodRepository experience, AiReviewConsent consent) {
        this(companyService, userService, applications, criteria, jobQueryService, profiles, experience, consent,
                Clock.systemUTC());
    }

    public DbApplicantSource(CompanyService companyService, UserService userService,
                             JobApplicationRepository applications, JobCriteriaRepository criteria,
                             JobQueryService jobQueryService, CandidateProfileService profiles,
                             ExperiencePeriodRepository experience, AiReviewConsent consent, Clock clock) {
        this.companyService = companyService;
        this.userService = userService;
        this.applications = applications;
        this.criteria = criteria;
        this.jobQueryService = jobQueryService;
        this.profiles = profiles;
        this.experience = experience;
        this.consent = consent;
        this.clock = clock;
    }

    @Override
    public ApplicantView load(Long recruiterId, Long applicationId) {
        if (!userService.getById(recruiterId).emailVerified()) {
            throw new AppException(HttpStatus.FORBIDDEN,
                    "Please verify your email address before using AI on candidate applications");
        }
        CompanySummary company = companyService.getOwnCompanySummary(recruiterId);
        if (company.status() != CompanyStatus.APPROVED) {
            throw new AppException(HttpStatus.FORBIDDEN,
                    "Your company must be approved before you can use AI on candidate applications");
        }

        JobApplication application = applications.findByIdAndCompanyId(applicationId, company.id())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        if (application.getStatus() == ApplicationStatus.WITHDRAWN) {
            throw new AppException(HttpStatus.CONFLICT, "This application was withdrawn by the candidate");
        }

        JobCriteriaRepository.Criteria job = criteria.findCriteria(application.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found"));
        List<String> jobSkills = jobQueryService.jobSkillMap(application.getJobId()).values().stream()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
        JobFacts jobFacts = new JobFacts(application.getJobId(), application.getJobTitle(),
                application.getCompanyName(), job.getLocation(), job.getWorkMode(), job.getMinExperienceYears(),
                job.getMaxExperienceYears(), jobSkills);

        Long candidateId = application.getCandidateUserId();
        List<ExperienceYears.Period> periods = experience.findDatesByUserId(candidateId).stream()
                .map(d -> new ExperienceYears.Period(d.getStartDate(), d.getEndDate())).toList();
        ApplicantFacts applicant = new ApplicantFacts(
                profiles.findSkillKeys(candidateId),
                ExperienceYears.totalYears(periods, LocalDate.now(clock.withZone(ZoneOffset.UTC))),
                firstNonBlank(application.getCurrentLocation(), profiles.findLocation(candidateId).orElse(null)),
                experience.findTitlesByUserId(candidateId),
                application.getCoverLetter(),
                consent.allowsAiReview(candidateId));
        return new ApplicantView(jobFacts, applicant);
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.strip();
        }
        return second == null || second.isBlank() ? null : second.strip();
    }
}