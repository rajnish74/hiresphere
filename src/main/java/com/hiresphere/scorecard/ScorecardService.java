package com.hiresphere.scorecard;

import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ScorecardService {

    private final InterviewScorecardRepository scorecardRepository;
    private final JobApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public ScorecardDtos.ScorecardSummaryResponse getSummary(Long recruiterUserId, Long applicationId) {
        Company company = requireCompany(recruiterUserId);
        verifyApplicationOwnership(applicationId, company.getId());

        List<InterviewScorecard> list = scorecardRepository
                .findAllByApplicationIdOrderByCreatedAtDesc(applicationId);

        int strongHire = 0;
        int hire = 0;
        int leanNo = 0;
        int noHire = 0;
        double sum = 0.0;

        for (InterviewScorecard sc : list) {
            sum += sc.getOverallScore();
            switch (sc.getRecommendation()) {
                case STRONG_HIRE -> strongHire++;
                case HIRE -> hire++;
                case LEAN_NO -> leanNo++;
                case NO_HIRE -> noHire++;
            }
        }

        double avg = list.isEmpty() ? 0.0 : Math.round((sum / list.size()) * 10.0) / 10.0;
        List<ScorecardDtos.ScorecardItem> items = list.stream()
                .map(ScorecardDtos.ScorecardItem::from)
                .toList();

        return new ScorecardDtos.ScorecardSummaryResponse(
                applicationId,
                list.size(),
                avg,
                strongHire,
                hire,
                leanNo,
                noHire,
                items
        );
    }

    @Transactional
    public ScorecardDtos.ScorecardItem create(
            Long recruiterUserId,
            Long applicationId,
            ScorecardDtos.SaveScorecardRequest req
    ) {
        Company company = requireCompany(recruiterUserId);
        verifyApplicationOwnership(applicationId, company.getId());
        User reviewer = userRepository.findById(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Reviewer account not found"));

        InterviewScorecard sc = new InterviewScorecard();
        sc.setApplicationId(applicationId);
        sc.setCompanyId(company.getId());
        sc.setReviewerUserId(reviewer.getId());
        sc.setReviewerName(reviewer.getFullName());
        applyFields(sc, req);
        sc.setCreatedAt(Instant.now());
        sc.setUpdatedAt(Instant.now());

        return ScorecardDtos.ScorecardItem.from(scorecardRepository.save(sc));
    }

    @Transactional
    public ScorecardDtos.ScorecardItem update(
            Long recruiterUserId,
            Long scorecardId,
            ScorecardDtos.SaveScorecardRequest req
    ) {
        Company company = requireCompany(recruiterUserId);
        InterviewScorecard sc = scorecardRepository.findByIdAndCompanyId(scorecardId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Scorecard not found"));

        applyFields(sc, req);
        sc.setUpdatedAt(Instant.now());
        return ScorecardDtos.ScorecardItem.from(scorecardRepository.save(sc));
    }

    @Transactional
    public void delete(Long recruiterUserId, Long scorecardId) {
        Company company = requireCompany(recruiterUserId);
        InterviewScorecard sc = scorecardRepository.findByIdAndCompanyId(scorecardId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Scorecard not found"));
        scorecardRepository.delete(sc);
    }

    private void applyFields(InterviewScorecard sc, ScorecardDtos.SaveScorecardRequest req) {
        sc.setRoundName(req.roundName().trim());
        sc.setTechnicalRating((short) req.technicalRating());
        sc.setProblemSolvingRating((short) req.problemSolvingRating());
        sc.setCommunicationRating((short) req.communicationRating());
        sc.setCultureFitRating((short) req.cultureFitRating());
        double avg = (req.technicalRating() + req.problemSolvingRating()
                + req.communicationRating() + req.cultureFitRating()) / 4.0;
        sc.setOverallScore(Math.round(avg * 10.0) / 10.0);
        sc.setRecommendation(req.recommendation());
        sc.setStrengths(cleanText(req.strengths()));
        sc.setConcerns(cleanText(req.concerns()));
        sc.setSummary(cleanText(req.summary()));
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN, "Company profile required"));
    }

    private void verifyApplicationOwnership(Long applicationId, Long companyId) {
        applicationRepository.findByIdAndCompanyId(applicationId, companyId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Application not found for your company"));
    }

    private String cleanText(String s) {
        if (s == null || s.isBlank()) return null;
        return s.trim();
    }
}