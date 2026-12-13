package com.hiresphere.referral.service;

import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.referral.dto.ClaimResultDto;
import com.hiresphere.referral.dto.CompanyReferralDto;
import com.hiresphere.referral.dto.CreateReferralRequest;
import com.hiresphere.referral.dto.ReferralItemDto;
import com.hiresphere.referral.entity.Referral;
import com.hiresphere.referral.repository.ReferralRepository;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReferralService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final ReferralRepository referralRepository;
    private final JobRepository jobRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    @Transactional
    public ReferralItemDto create(Long recruiterUserId, CreateReferralRequest req) {
        User referrer = userRepository.findById(recruiterUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Company company = companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new BadRequestException("Create your company profile first"));

        String cleanEmail = req.candidateEmail().trim().toLowerCase();
        if (referrer.getEmail().equalsIgnoreCase(cleanEmail)) {
            throw new BadRequestException("You cannot refer yourself");
        }

        // Only allow referrals for jobs owned by this recruiter's company
        Job job = jobRepository.findByIdAndCompanyId(req.jobId(), company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found in your company"));

        if (referralRepository.existsByReferrerUserIdAndJobIdAndCandidateEmailIgnoreCase(
                recruiterUserId, req.jobId(), cleanEmail)) {
            throw new BadRequestException("You have already referred this person for this job");
        }

        String code = generateUniqueCode();
        String cleanNote = (req.note() == null || req.note().isBlank()) ? null : req.note().trim();

        Referral saved = referralRepository.save(
                new Referral(recruiterUserId, req.jobId(), req.candidateName().trim(), cleanEmail, cleanNote, code));

        return ReferralItemDto.from(saved, job.getTitle(), company.getName());
    }

    @Transactional(readOnly = true)
    public List<CompanyReferralDto> listForCompany(Long recruiterUserId) {
        Company company = companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new BadRequestException("Create your company profile first"));

        List<Job> companyJobs = jobRepository.findByCompanyId(company.getId(), Pageable.unpaged()).getContent();
        if (companyJobs.isEmpty()) return List.of();

        Map<Long, String> jobTitles = companyJobs.stream()
                .collect(Collectors.toMap(Job::getId, Job::getTitle));

        List<Referral> referrals = referralRepository.findByJobIdInOrderByCreatedAtDesc(jobTitles.keySet());
        if (referrals.isEmpty()) return List.of();

        Set<Long> referrerIds = referrals.stream().map(Referral::getReferrerUserId).collect(Collectors.toSet());
        Map<Long, User> referrers = userRepository.findAllById(referrerIds).stream()
                .collect(Collectors.toMap(User::getId, u -> u));

        return referrals.stream().map(r -> {
            User ref = referrers.get(r.getReferrerUserId());
            return CompanyReferralDto.from(
                    r,
                    jobTitles.getOrDefault(r.getJobId(), "Job #" + r.getJobId()),
                    ref != null ? ref.getFullName() : "User #" + r.getReferrerUserId(),
                    ref != null ? ref.getEmail() : ""
            );
        }).toList();
    }

    @Transactional
    public CompanyReferralDto markHired(Long recruiterUserId, Long referralId) {
        Company company = companyRepository.findByOwnerId(recruiterUserId)
                .orElseThrow(() -> new BadRequestException("Create your company profile first"));

        Referral referral = referralRepository.findById(referralId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral not found"));

        Job job = jobRepository.findByIdAndCompanyId(referral.getJobId(), company.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Referral does not belong to your company"));

        referral.markHired();
        User ref = userRepository.findById(referral.getReferrerUserId()).orElse(null);
        return CompanyReferralDto.from(
                referral,
                job.getTitle(),
                ref != null ? ref.getFullName() : "User #" + referral.getReferrerUserId(),
                ref != null ? ref.getEmail() : ""
        );
    }

    @Transactional
    public ClaimResultDto claim(Long candidateUserId, String rawCode) {
        String code = rawCode.trim().toUpperCase();
        Referral referral = referralRepository.findByReferralCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid referral code"));

        if (referral.getReferrerUserId().equals(candidateUserId)) {
            throw new BadRequestException("You cannot claim your own referral code");
        }
        if (referral.getStatus() != Referral.Status.INVITED) {
            throw new BadRequestException("This referral code has already been claimed");
        }

        referral.markClaimed(candidateUserId);
        Job job = jobRepository.findById(referral.getJobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));
        String company = companyRepository.findById(job.getCompanyId())
                .map(Company::getName).orElse("Company");

        return new ClaimResultDto(job.getId(), job.getTitle(), company, referral.getReferralCode());
    }

    private String generateUniqueCode() {
        byte[] bytes = new byte[4];
        RANDOM.nextBytes(bytes);
        return "REF-" + HexFormat.of().formatHex(bytes).toUpperCase();
    }
}