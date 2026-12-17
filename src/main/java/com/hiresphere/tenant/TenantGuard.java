package com.hiresphere.tenant;

import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class TenantGuard {

    public Long requireCompanyId() {
        Long companyId = TenantContext.companyId();
        if (companyId == null) {
            throw new AccessDeniedException("No active tenant workspace bound to this request.");
        }
        return companyId;
    }

    public void assertSameTenant(Long resourceCompanyId, String resourceType) {
        Long currentCompanyId = requireCompanyId();
        if (resourceCompanyId == null || !currentCompanyId.equals(resourceCompanyId)) {
            log.warn("[TENANT_SECURITY] Cross-tenant access blocked: userId={} tenantId={} attempted {} owned by tenantId={}",
                    TenantContext.userId(), currentCompanyId, resourceType, resourceCompanyId);
            throw new AccessDeniedException("Cross-tenant access denied.");
        }
    }
}