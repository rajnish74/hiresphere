package com.hiresphere.recruiter.service;

import com.hiresphere.common.dto.PageResponse;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.common.exception.BadRequestException;
import com.hiresphere.common.exception.DuplicateResourceException;
import com.hiresphere.common.exception.ResourceNotFoundException;
import com.hiresphere.common.util.CountUtil;
import com.hiresphere.common.util.PageUtil;
import com.hiresphere.common.util.TextUtil;
import com.hiresphere.recruiter.dto.*;
import com.hiresphere.recruiter.entity.Company;
import com.hiresphere.recruiter.entity.CompanyStatus;
import com.hiresphere.recruiter.event.CompanyStatusChangedEvent;
import com.hiresphere.recruiter.repository.CompanyRepository;
import com.hiresphere.team.CompanyTeamMemberRepository;
import com.hiresphere.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompanyService {

    private final CompanyRepository companyRepository;
    private final CompanyTeamMemberRepository teamMemberRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    // ---------- Recruiter side ----------

    @Transactional
    public CompanyResponse create(Long userId, CompanyRequest req) {
        if (companyRepository.findByOwnerId(userId).isPresent()) {
            throw new DuplicateResourceException("You already have a company profile");
        }
        if (teamMemberRepository.findFirstByUserIdAndStatus(userId, "ACTIVE").isPresent()) {
            throw new AppException(HttpStatus.FORBIDDEN,
                    "You are already a member of a company workspace. Only workspace owners can create a company.");
        }
        Company company = new Company();
        company.setOwnerId(userId);
        apply(company, req);
        return CompanyResponse.from(companyRepository.save(company));
    }

    @Transactional(readOnly = true)
    public CompanyResponse getMine(Long userId) {
        return CompanyResponse.from(findAccessibleCompany(userId));
    }

    @Transactional
    public CompanyResponse update(Long userId, CompanyRequest req) {
        Company company = companyRepository.findByOwnerId(userId)
                .orElseThrow(() -> new AppException(HttpStatus.FORBIDDEN,
                        "Only the workspace Owner can edit company profile details"));

        boolean identityChanged = !company.getName().equals(req.name().trim())
                || !Objects.equals(company.getWebsite(), req.website());

        apply(company, req);

        CompanyStatus status = company.getVerificationStatus();
        if (status == CompanyStatus.REJECTED || (status == CompanyStatus.APPROVED && identityChanged)) {
            company.resubmit();
        }
        return CompanyResponse.from(company);
    }

    @Transactional(readOnly = true)
    public CompanySummary getOwnCompanySummary(Long userId) {
        Company c = companyRepository.findByOwnerId(userId)
                .or(() -> teamMemberRepository.findFirstByUserIdAndStatus(userId, "ACTIVE")
                        .flatMap(m -> companyRepository.findById(m.getCompanyId())))
                .orElseThrow(() -> new BadRequestException("Create your company profile first"));
        return new CompanySummary(c.getId(), c.getName(), c.getVerificationStatus());
    }

    @Transactional(readOnly = true)
    public Map<CompanyStatus, Long> countByStatus() {
        return CountUtil.toEnumMap(CompanyStatus.class, companyRepository.countGroupedByStatus());
    }

    // ---------- Admin side ----------

    @Transactional(readOnly = true)
    public PageResponse<AdminCompanyResponse> listByStatus(CompanyStatus status, int page, int size) {
        Page<Company> result = companyRepository.findByVerificationStatus(status, PageUtil.newestFirst(page, size));

        Set<Long> ownerIds = result.getContent().stream()
                .map(Company::getOwnerId)
                .collect(Collectors.toSet());
        Map<Long, String> emails = userService.getEmails(ownerIds);

        return PageResponse.of(result, c -> AdminCompanyResponse.from(c, emails.get(c.getOwnerId())));
    }

    @Transactional
    public CompanyResponse approve(Long companyId, Long adminId) {
        Company company = findById(companyId);
        company.approve(adminId);
        publishStatus(company);
        return CompanyResponse.from(company);
    }

    @Transactional
    public CompanyResponse reject(Long companyId, Long adminId, String reason) {
        Company company = findById(companyId);
        company.reject(adminId, reason.trim());
        publishStatus(company);
        return CompanyResponse.from(company);
    }

    @Transactional
    public CompanyResponse suspend(Long companyId, Long adminId, String reason) {
        Company company = findById(companyId);
        company.suspend(adminId, reason.trim());
        publishStatus(company);
        return CompanyResponse.from(company);
    }

    private void publishStatus(Company c) {
        eventPublisher.publishEvent(new CompanyStatusChangedEvent(
                c.getId(), c.getOwnerId(), c.getName(), c.getVerificationStatus(), c.getRejectionReason()));
    }

    @Transactional(readOnly = true)
    public Map<Long, String> getNames(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return companyRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Company::getId, Company::getName));
    }

    @Transactional(readOnly = true)
    public Optional<Long> getOwnerId(Long companyId) {
        return companyRepository.findById(companyId).map(Company::getOwnerId);
    }

    // ---------- helpers ----------

    private Company findAccessibleCompany(Long userId) {
        return companyRepository.findByOwnerId(userId)
                .or(() -> teamMemberRepository.findFirstByUserIdAndStatus(userId, "ACTIVE")
                        .flatMap(m -> companyRepository.findById(m.getCompanyId())))
                .orElseThrow(() -> new ResourceNotFoundException("Company profile not created yet"));
    }

    private Company findById(Long id) {
        return companyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
    }

    private void apply(Company c, CompanyRequest r) {
        c.setName(r.name().trim());
        c.setWebsite(r.website());
        c.setIndustry(TextUtil.blankToNull(r.industry()));
        c.setDescription(TextUtil.blankToNull(r.description()));
        c.setLocation(TextUtil.blankToNull(r.location()));
    }

    @Transactional(readOnly = true)
    public Optional<PublicCompanyInfo> findApproved(Long id) {
        return companyRepository.findByIdAndVerificationStatus(id, CompanyStatus.APPROVED)
                .map(c -> new PublicCompanyInfo(c.getId(), c.getName(), c.getWebsite(), c.getIndustry(),
                        c.getDescription(), c.getLocation()));
    }
}