package com.hiresphere.tenant.dto;

import java.time.Instant;

public record TenantSecurityPostureDto(
        String tenantCode,
        Long companyId,
        String companyName,
        boolean verified,
        String isolationMode,
        boolean mdcTracingEnabled,
        boolean rbacEnforced,
        int scopedJobsCount,
        int scopedApplicationsCount,
        int scopedInterviewsCount,
        Instant checkedAt
) {}