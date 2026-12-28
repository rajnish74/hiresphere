package com.hiresphere.agent;

import com.hiresphere.agent.dto.ApproveDraftRequest;
import com.hiresphere.agent.dto.HiringAgentResponse;
import com.hiresphere.agent.dto.RunHiringAgentRequest;
import com.hiresphere.agent.service.HiringAgentService;
import com.hiresphere.ai.AiClient;
import com.hiresphere.common.exception.AppException;
import com.hiresphere.notification.service.EmailService;
import com.hiresphere.rag.service.GeminiEmbeddingService;
import com.hiresphere.rag.service.RecruiterRagService;
import com.hiresphere.recruiter.dto.CompanySummary;
import com.hiresphere.recruiter.entity.CompanyStatus;
import com.hiresphere.recruiter.service.CompanyService;
import com.hiresphere.tenant.TenantGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HiringAgentServiceTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private CompanyService companyService;
    @Mock private TenantGuard tenantGuard;
    @Mock private RecruiterRagService ragService;
    @Mock private GeminiEmbeddingService embeddingService;
    @Mock private AiClient aiClient;
    @Mock private EmailService emailService;

    private HiringAgentService service;

    @BeforeEach
    void setUp() {
        service = new HiringAgentService(
                jdbc, companyService, tenantGuard, ragService,
                embeddingService, aiClient, emailService, JsonMapper.builder().build());
    }

    @Test
    void runWorkflow_returnsCleanEmptyTraceWhenNoActiveApplicants() {
        when(companyService.getOwnCompanySummary(2L))
                .thenReturn(new CompanySummary(100L, "NexGrid Data", CompanyStatus.APPROVED));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(100L))).thenReturn(List.of());

        HiringAgentResponse res = service.runWorkflow(2L, new RunHiringAgentRequest(null, "Shortlist top Java devs", 3));

        assertThat(res.drafts()).isEmpty();
        assertThat(res.trace()).hasSize(1);
        assertThat(res.trace().get(0).phase()).isEqualTo("RETRIEVE");
        verify(tenantGuard).assertSameTenant(100L, "HIRING_AGENT");
        verifyNoInteractions(emailService);
    }

    @Test
    void approveAndSend_blocksCrossTenantOrMissingApplicant() {
        when(companyService.getOwnCompanySummary(2L))
                .thenReturn(new CompanySummary(100L, "NexGrid Data", CompanyStatus.APPROVED));
        when(jdbc.query(anyString(), any(RowMapper.class), eq(777L), eq(100L))).thenReturn(List.of());

        assertThatThrownBy(() -> service.approveAndSend(2L,
                new ApproveDraftRequest(777L, "Interview Invite", "We would love to interview you this week.")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Applicant not found");

        verifyNoInteractions(emailService);
    }
}
