package com.hiresphere.subscription;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.events.HiringEventPublisher;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.subscription.entity.CompanySubscription;
import com.hiresphere.subscription.entity.SubscriptionPlan;
import com.hiresphere.subscription.repository.CompanySubscriptionRepository;
import com.hiresphere.subscription.repository.SubscriptionEventRepository;
import com.hiresphere.subscription.service.SubscriptionService;
import com.hiresphere.tenant.TenantGuard;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SubscriptionQuotaTest {

    @Test
    void shouldBlockPublishWhenActiveJobsReachPlanLimit() {
        CompanySubscriptionRepository subRepo = mock(CompanySubscriptionRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        CompanySubscription freeSub = new CompanySubscription();
        freeSub.setCompanyId(10L);
        freeSub.setPlanCode(SubscriptionPlan.FREE.name());
        freeSub.setMaxActiveJobs(3);

        when(subRepo.findByCompanyId(10L)).thenReturn(Optional.of(freeSub));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(10L))).thenReturn(3);

        SubscriptionService service = new SubscriptionService(
                subRepo, mock(SubscriptionEventRepository.class), mock(CompanyService.class),
                mock(TenantGuard.class), jdbc, mock(HiringEventPublisher.class));

        assertThatThrownBy(() -> service.assertCanPublishJob(10L))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getStatus()).isEqualTo(HttpStatus.PAYMENT_REQUIRED));
    }

    @Test
    void shouldAllowPublishWhenBelowPlanLimit() {
        CompanySubscriptionRepository subRepo = mock(CompanySubscriptionRepository.class);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);

        CompanySubscription proSub = new CompanySubscription();
        proSub.setCompanyId(10L);
        proSub.setPlanCode(SubscriptionPlan.PRO.name());
        proSub.setMaxActiveJobs(25);

        when(subRepo.findByCompanyId(10L)).thenReturn(Optional.of(proSub));
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(10L))).thenReturn(5);

        SubscriptionService service = new SubscriptionService(
                subRepo, mock(SubscriptionEventRepository.class), mock(CompanyService.class),
                mock(TenantGuard.class), jdbc, mock(HiringEventPublisher.class));

        assertThatCode(() -> service.assertCanPublishJob(10L)).doesNotThrowAnyException();
    }
}