package com.hiresphere.tenant.service;

import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.tenant.TenantGuard;
import com.hiresphere.tenant.dto.TenantSecurityPostureDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class TenantSecurityService {

    private final TenantGuard tenantGuard;
    private final CompanyService companyService;
    private final JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public TenantSecurityPostureDto getPosture(Long recruiterUserId) {
        Long companyId = tenantGuard.requireCompanyId();
        var summary = companyService.getOwnCompanySummary(recruiterUserId);
        tenantGuard.assertSameTenant(summary.id(), "COMPANY_WORKSPACE");

        int jobs = queryCount("SELECT COUNT(*) FROM jobs WHERE company_id = ?", companyId);
        int apps = queryCount("SELECT COUNT(*) FROM applications WHERE company_id = ?", companyId);
        int interviews = queryCount(
                "SELECT COUNT(*) FROM interviews i JOIN applications a ON a.id = i.application_id WHERE a.company_id = ?",
                companyId);

        String code = String.format("TENANT-%03d", companyId);
        return new TenantSecurityPostureDto(
                code,
                companyId,
                summary.name(),
                "VERIFIED".equalsIgnoreCase(summary.status() == null ? "" : summary.status().name()),
                "STRICT_TENANT_SCOPED",
                true,
                true,
                jobs,
                apps,
                interviews,
                Instant.now()
        );
    }

    private int queryCount(String sql, Long companyId) {
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, companyId);
        return count == null ? 0 : count;
    }
}