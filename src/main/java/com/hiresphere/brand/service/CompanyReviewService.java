package com.hiresphere.brand.service;

import com.hiresphere.application.entity.ApplicationStatus;
import com.hiresphere.application.repository.JobApplicationRepository;
import com.hiresphere.brand.dto.*;
import com.hiresphere.brand.entity.CompanyReview;
import com.hiresphere.brand.entity.ReviewerBadge;
import com.hiresphere.brand.repository.CompanyReviewRepository;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CompanyReviewService {

    private final CompanyReviewRepository reviewRepository;
    private final CompanyRepository companyRepository;
    private final JobApplicationRepository applicationRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<CompanyReviewDto> listForCompany(Long companyId, Long viewerUserId) {
        return reviewRepository.findByCompanyIdOrderByCreatedAtDesc(companyId)
                .stream()
                .map(r -> CompanyReviewDto.from(r, viewerUserId))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CompanyReviewDto> listForRecruiter(Long recruiterUserId) {
        Company company = requireCompany(recruiterUserId);
        return reviewRepository.findByCompanyIdOrderByCreatedAtDesc(company.getId())
                .stream()
                .map(r -> CompanyReviewDto.from(r, null))
                .toList();
    }

    @Transactional
    public CompanyReviewDto upsertCandidateReview(Long candidateUserId, Long companyId, UpsertReviewRequest req) {
        if (!companyRepository.existsById(companyId)) {
            throw new AppException(HttpStatus.NOT_FOUND, "Company not found");
        }
        User user = userRepository.findById(candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "User not found"));

        ReviewerBadge badge = resolveBadge(companyId, candidateUserId);
        String displayName = (user.getFullName() != null && !user.getFullName().isBlank())
                ? user.getFullName().trim()
                : "HireSphere Member";
        String role = (req.roleTitle() != null && !req.roleTitle().isBlank()) ? req.roleTitle().trim() : null;

        CompanyReview review = reviewRepository.findByCompanyIdAndAuthorUserId(companyId, candidateUserId)
                .map(existing -> {
                    existing.updateContent(
                            displayName, req.anonymous(), role, badge,
                            (short) req.overallRating(), (short) req.interviewRating(),
                            (short) req.cultureRating(), (short) req.compensationRating(),
                            req.recommendsCompany(), req.headline().trim(), req.pros().trim(), req.cons().trim()
                    );
                    return existing;
                })
                .orElseGet(() -> new CompanyReview(
                        companyId, candidateUserId, displayName, req.anonymous(), role, badge,
                        (short) req.overallRating(), (short) req.interviewRating(),
                        (short) req.cultureRating(), (short) req.compensationRating(),
                        req.recommendsCompany(), req.headline().trim(), req.pros().trim(), req.cons().trim()
                ));

        return CompanyReviewDto.from(reviewRepository.save(review), candidateUserId);
    }

    @Transactional
    public void deleteCandidateReview(Long candidateUserId, Long companyId) {
        CompanyReview review = reviewRepository.findByCompanyIdAndAuthorUserId(companyId, candidateUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Review not found"));
        reviewRepository.delete(review);
    }

    @Transactional
    public CompanyReviewDto replyAsRecruiter(Long recruiterUserId, Long reviewId, ReplyReviewRequest req) {
        Company company = requireCompany(recruiterUserId);
        CompanyReview review = reviewRepository.findByIdAndCompanyId(reviewId, company.getId())
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Review not found for your company"));
        review.setOfficialReply(req.reply().trim());
        return CompanyReviewDto.from(reviewRepository.save(review), null);
    }

    public ReviewSummaryDto summarize(List<CompanyReviewDto> reviews) {
        long count = reviews.size();
        if (count == 0) {
            return new ReviewSummaryDto(0, 0, 0, 0, 0, 0);
        }
        double overall = round1(reviews.stream().mapToInt(CompanyReviewDto::overallRating).average().orElse(0));
        double interview = round1(reviews.stream().mapToInt(CompanyReviewDto::interviewRating).average().orElse(0));
        double culture = round1(reviews.stream().mapToInt(CompanyReviewDto::cultureRating).average().orElse(0));
        double comp = round1(reviews.stream().mapToInt(CompanyReviewDto::compensationRating).average().orElse(0));
        long recCount = reviews.stream().filter(CompanyReviewDto::recommendsCompany).count();
        int recPct = (int) Math.round((recCount * 100.0) / count);
        return new ReviewSummaryDto(count, overall, interview, culture, comp, recPct);
    }

    private ReviewerBadge resolveBadge(Long companyId, Long candidateUserId) {
        if (applicationRepository.existsByCompanyIdAndCandidateUserIdAndStatus(
                companyId, candidateUserId, ApplicationStatus.HIRED)) {
            return ReviewerBadge.VERIFIED_HIRE;
        }
        if (applicationRepository.existsByCompanyIdAndCandidateUserId(companyId, candidateUserId)) {
            return ReviewerBadge.VERIFIED_APPLICANT;
        }
        return ReviewerBadge.COMMUNITY;
    }

    private Company requireCompany(Long recruiterUserId) {
        return companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Company profile not found"));
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}