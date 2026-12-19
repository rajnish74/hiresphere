package com.hiresphere.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantGuardTest {

    private final TenantGuard guard = new TenantGuard();

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void shouldAllowAccessWithinSameTenant() {
        TenantContext.set(7L, 101L, "RECRUITER");

        assertThat(guard.requireCompanyId()).isEqualTo(101L);
        assertThatCode(() -> guard.assertSameTenant(101L, "JOB")).doesNotThrowAnyException();
    }

    @Test
    void shouldBlockCrossTenantAccess() {
        TenantContext.set(7L, 101L, "RECRUITER");

        assertThatThrownBy(() -> guard.assertSameTenant(202L, "COMPANY_SUBSCRIPTION"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cross-tenant");
    }

    @Test
    void shouldBlockWhenResourceTenantIsNull() {
        TenantContext.set(7L, 101L, "RECRUITER");

        assertThatThrownBy(() -> guard.assertSameTenant(null, "JOB"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldBlockWhenNoTenantBoundToRequest() {
        TenantContext.clear();

        assertThatThrownBy(guard::requireCompanyId)
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("No active tenant");
    }
}