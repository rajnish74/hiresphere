package com.hiresphere.referral.service;

import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.job.entity.Job;
import com.hiresphere.job.repository.JobRepository;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.referral.dto.ClaimResultDto;
import com.hiresphere.referral.dto.CreateReferralRequest;
import com.hiresphere.referral.dto.ReferralDashboardDto;
import com.hiresphere.referral.dto.ReferralItemDto;
import com.hiresphere.referral.entity.Referral;
import com.hiresphere.referral.repository.ReferralRepository;
import com.hiresphere.user.entity.User;
import com.hiresphere.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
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
    public ReferralItemDto create(Long referrerUserId, CreateReferralRequest req) {
        User referrer = userRepository.findById(referrerUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String cleanEmail = req.candidateEmail().trim().toLowerCase();
        if (referrer.getEmail().equalsIgnoreCase(cleanEmail)) {
            throw new BadRequestException("You cannot refer yourself");
        }

        Job job = jobRepository.findById(req.jobId())
                .orElseThrow(() -> new ResourceNotFoundException("Job not found"));

        if (referralRepository.existsByReferrerUserIdAndJobIdAndCandidateEmailIgnoreCase(
                referrerUserId, req.jobId(), cleanEmail)) {
            throw new BadRequestException("You have already referred this person for this job");
        }

        String code = generateUniqueCode();
        String cleanNote = (req.note() == null || req.note().isBlank()) ? null : req.note().trim();

        Referral saved = referralRepository.save(
                new Referral(referrerUserId, req.jobId(), req.candidateName().trim(), cleanEmail, cleanNote, code));

        String companyName = companyRepository.findById(job.getCompanyId())
                .map(Company::getName).orElse("Company");

        return ReferralItemDto.from(saved, job.getTitle(), companyName);
    }

    @Transactional(readOnly = true)
    public ReferralDashboardDto listMine(Long referrerUserId) {
        List<Referral> referrals = referralRepository.findByReferrerUserIdOrderByCreatedAtDesc(referrerUserId);
        if (referrals.isEmpty()) {
            return new ReferralDashboardDto(0, 0, 0, 0, List.of());
        }

        // Batch-load jobs and companies to avoid N+1 queries
        Set<Long> jobIds = referrals.stream().map(Referral::getJobId).collect(Collectors.toSet());
        Map<Long, Job> jobsById = jobRepository.findAllById(jobIds).stream()
                .collect(Collectors.toMap(Job::getId, j -> j));

        Set<Long> companyIds = jobsById.values().stream().map(Job::getCompanyId).collect(Collectors.toSet());
        Map<Long, String> companiesById = companyRepository.findAllById(companyIds).stream()
                .collect(Collectors.toMap(Company::getId, Company::getName));

        List<ReferralItemDto> items = referrals.stream().map(r -> {
            Job j = jobsById.get(r.getJobId());
            String title = j != null ? j.getTitle() : "Job #" + r.getJobId();
            String company = j != null ? companiesById.getOrDefault(j.getCompanyId(), "Company") : "Company";
            return ReferralItemDto.from(r, title, company);
        }).toList();

        long invited = referrals.stream().filter(r -> r.getStatus() == Referral.Status.INVITED).count();
        long claimed = referrals.stream().filter(r -> r.getStatus() == Referral.Status.CLAIMED).count();
        long hired = referrals.stream().filter(r -> r.getStatus() == Referral.Status.HIRED).count();

        return new ReferralDashboardDto(referrals.size(), invited, claimed, hired, items);
    }

    @Transactional
    public ClaimResultDto claim(Long userId, String rawCode) {
        String code = rawCode.trim().toUpperCase();
        Referral referral = referralRepository.findByReferralCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid referral code"));

        if (referral.getReferrerUserId().equals(userId)) {
            throw new BadRequestException("You cannot claim your own referral code");
        }
        if (referral.getStatus() != Referral.Status.INVITED) {
            throw new BadRequestException("This referral code has already been claimed");
        }

        referral.markClaimed(userId);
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