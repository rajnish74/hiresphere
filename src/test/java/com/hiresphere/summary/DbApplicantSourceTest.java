package com.hiresphere.summary;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.entity.JobApplication;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.candidate.ai.AiReviewConsent;
import com.hiresphere.candidate.repository.ExperiencePeriodRepository;
import com.hiresphere.candidate.service.CandidateProfileService;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.entity.WorkMode;
import com.hiresphere.job.service.JobQueryService;
import com.hiresphere.recruiter.dto.CompanySummary;
import com.hiresphere.recruiter.entity.CompanyStatus;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.user.dto.UserResponse;
import com.hiresphere.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DbApplicantSourceTest {

    private static final Long RECRUITER = 7L;
    private static final Long COMPANY = 5L;
    private static final Long APPLICATION = 100L;
    private static final Long CANDIDATE = 42L;
    private static final Long JOB = 10L;

    @Mock
    private CompanyService companyService;
    @Mock
    private UserService userService;
    @Mock
    private JobApplicationRepository applications;
    @Mock
    private JobCriteriaRepository criteria;
    @Mock
    private JobQueryService jobQueryService;
    @Mock
    private CandidateProfileService profiles;
    @Mock
    private ExperiencePeriodRepository experience;
    @Mock
    private AiReviewConsent consent;

    private DbApplicantSource source;

    @BeforeEach
    void setUp() {
        source = new DbApplicantSource(companyService, userService, applications, criteria, jobQueryService, profiles,
                experience, consent, Clock.fixed(Instant.parse("2026-11-12T10:00:00Z"), ZoneOffset.UTC));
    }

    private void recruiter(boolean verified, CompanyStatus status) {
        UserResponse user = mock(UserResponse.class);
        when(user.emailVerified()).thenReturn(verified);
        when(userService.getById(RECRUITER)).thenReturn(user);
        CompanySummary company = mock(CompanySummary.class);
        when(company.id()).thenReturn(COMPANY);
        when(company.status()).thenReturn(status);
        when(companyService.getOwnCompanySummary(RECRUITER)).thenReturn(company);
    }

    private JobApplication application(String letter, String city) {
        JobApplication a = new JobApplication();
        a.setJobId(JOB);
        a.setCompanyId(COMPANY);
        a.setCandidateUserId(CANDIDATE);
        a.setJobTitle("Java Backend Developer");
        a.setCompanyName("Acme");
        a.setCoverLetter(letter);
        a.setCurrentLocation(city);
        return a;
    }

    private JobCriteriaRepository.Criteria jobCriteria() {
        JobCriteriaRepository.Criteria c = mock(JobCriteriaRepository.Criteria.class);
        when(c.getWorkMode()).thenReturn(WorkMode.HYBRID);
        when(c.getMinExperienceYears()).thenReturn(3);
        when(c.getMaxExperienceYears()).thenReturn(6);
        when(c.getLocation()).thenReturn("Pune");
        return c;
    }

    private static ExperiencePeriodRepository.Dates dates(String start, String end) {
        return new ExperiencePeriodRepository.Dates() {
            @Override
            public LocalDate getStartDate() {
                return start == null ? null : LocalDate.parse(start);
            }

            @Override
            public LocalDate getEndDate() {
                return end == null ? null : LocalDate.parse(end);
            }
        };
    }

    private void everythingFound(JobApplication application) {
        recruiter(true, CompanyStatus.APPROVED);

        when(applications.findByIdAndCompanyId(APPLICATION, COMPANY))
                .thenReturn(Optional.of(application));

        // Create and stub the mock before starting another stubbing
        JobCriteriaRepository.Criteria jobCriteriaValue = jobCriteria();

        when(criteria.findCriteria(JOB))
                .thenReturn(Optional.of(jobCriteriaValue));

        when(jobQueryService.jobSkillMap(JOB)).thenReturn(new LinkedHashMap<>(Map.of(
                "java", "Java",
                "spring boot", "Spring Boot",
                "postgresql", "PostgreSQL"
        )));

        when(profiles.findSkillKeys(CANDIDATE)).thenReturn(Set.of("java"));
        when(profiles.findLocation(CANDIDATE)).thenReturn(Optional.of("Patna, Bihar"));
        when(experience.findDatesByUserId(CANDIDATE))
                .thenReturn(List.of(dates("2023-11-12", null)));
        when(experience.findTitlesByUserId(CANDIDATE))
                .thenReturn(List.of("Backend Developer", "QA Intern"));
        when(consent.allowsAiReview(CANDIDATE)).thenReturn(true);
    }
    private void assertFails(HttpStatus status) {
        assertThatThrownBy(() -> source.load(RECRUITER, APPLICATION))
                .isInstanceOfSatisfying(AppException.class, e -> assertThat(e.getStatus()).isEqualTo(status));
    }

    @Test
    void shouldBuildTheViewFromTheApplicationTheJobAndTheProfile() {
        everythingFound(application("I like APIs.", "Patna"));

        ApplicantView view = source.load(RECRUITER, APPLICATION);

        assertThat(view.job().id()).isEqualTo(JOB);
        assertThat(view.job().title()).isEqualTo("Java Backend Developer");
        assertThat(view.job().location()).isEqualTo("Pune");
        assertThat(view.job().workMode()).isEqualTo(WorkMode.HYBRID);
        assertThat(view.job().minYears()).isEqualTo(3);
        assertThat(view.job().maxYears()).isEqualTo(6);
        assertThat(view.applicant().skillKeys()).containsExactly("java");
        assertThat(view.applicant().experienceYears()).isEqualTo(3);
        assertThat(view.applicant().location()).isEqualTo("Patna");
        assertThat(view.applicant().pastRoleTitles()).containsExactly("Backend Developer", "QA Intern");
        assertThat(view.applicant().coverLetter()).isEqualTo("I like APIs.");
        assertThat(view.applicant().aiAllowed()).isTrue();
    }

    @Test
    void theJobSkillsShouldBeSortedByNameWhateverOrderTheMapGivesSoTheCacheKeyIsStable() {
        everythingFound(application(null, null));
        Map<String, String> reversed = new LinkedHashMap<>();
        reversed.put("spring boot", "Spring Boot");
        reversed.put("postgresql", "postgresql");
        reversed.put("java", "Java");
        when(jobQueryService.jobSkillMap(JOB)).thenReturn(reversed);

        assertThat(source.load(RECRUITER, APPLICATION).job().skills()).containsExactly("Java", "postgresql", "Spring Boot");
    }

    @Test
    void aCandidateWhoHasNotAllowedItShouldBeMarkedSoTheGeneratorNeverCallsTheAi() {
        everythingFound(application("I like APIs.", null));
        when(consent.allowsAiReview(CANDIDATE)).thenReturn(false);

        assertThat(source.load(RECRUITER, APPLICATION).applicant().aiAllowed()).isFalse();
    }

    @Test
    void theCityTheCandidateTypedWhileApplyingShouldWinThenTheProfileThenNothing() {
        everythingFound(application("x", "  Delhi "));
        assertThat(source.load(RECRUITER, APPLICATION).applicant().location()).isEqualTo("Delhi");

        everythingFound(application("x", "   "));
        assertThat(source.load(RECRUITER, APPLICATION).applicant().location()).isEqualTo("Patna, Bihar");

        everythingFound(application("x", null));
        when(profiles.findLocation(CANDIDATE)).thenReturn(Optional.empty());
        assertThat(source.load(RECRUITER, APPLICATION).applicant().location()).isNull();
    }

    @Test
    void anApplicationOfAnotherCompanyShouldBeNotFoundAndNothingAboutTheCandidateShouldBeRead() {
        recruiter(true, CompanyStatus.APPROVED);
        when(applications.findByIdAndCompanyId(APPLICATION, COMPANY)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> source.load(RECRUITER, APPLICATION)).isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(criteria, jobQueryService, profiles, experience, consent);
    }

    @Test
    void aRecruiterWithAnUnverifiedEmailShouldBeRefusedBeforeAnyApplicationIsLookedUp() {
        recruiter(false, CompanyStatus.APPROVED);

        assertFails(HttpStatus.FORBIDDEN);

        verifyNoInteractions(applications, profiles, consent);
    }

    @Test
    void aCompanyThatIsNotApprovedShouldBeRefusedBeforeAnyApplicationIsLookedUp() {
        CompanyStatus notApproved = Arrays.stream(CompanyStatus.values()).filter(s -> s != CompanyStatus.APPROVED)
                .findFirst().orElseThrow();
        recruiter(true, notApproved);

        assertFails(HttpStatus.FORBIDDEN);

        verifyNoInteractions(applications, profiles, consent);
    }

    @Test
    void aWithdrawnApplicationShouldBeRefusedAndNothingAboutTheCandidateShouldBeRead() {
        JobApplication withdrawn = application("I like APIs.", "Patna");
        withdrawn.transitionTo(ApplicationStatus.WITHDRAWN, CANDIDATE, null);
        everythingFound(withdrawn);

        assertFails(HttpStatus.CONFLICT);

        verifyNoInteractions(profiles, experience, consent);
    }

    @Test
    void aMissingJobRowShouldAlsoLookLikeANotFoundApplication() {
        everythingFound(application("x", null));
        when(criteria.findCriteria(JOB)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> source.load(RECRUITER, APPLICATION)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void theViewShouldNeverCarryTheNameContactEmployerOrResumeOfTheCandidate() {
        everythingFound(application("x", null));
        JobApplication a = application("x", null);
        a.setCandidateName("Asha Verma");
        a.setPhone("9876543210");
        a.setResumeStorageKey("resume-key");
        when(applications.findByIdAndCompanyId(APPLICATION, COMPANY)).thenReturn(Optional.of(a));

        ApplicantView view = source.load(RECRUITER, APPLICATION);

        assertThat(view.toString()).doesNotContain("Asha").doesNotContain("9876543210").doesNotContain("resume-key");
    }
}