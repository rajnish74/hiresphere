package com.hiresphere.support;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.notification.service.EmailService;
import com.hiresphere.support.dto.AdminReplyRequest;
import com.hiresphere.support.dto.CreateTicketRequest;
import com.hiresphere.support.dto.SupportTicketDto;
import com.hiresphere.support.entity.SupportTicket;
import com.hiresphere.support.entity.SupportTicketStatus;
import com.hiresphere.support.repository.SupportTicketRepository;
import com.hiresphere.support.service.SupportTicketService;
import com.hiresphere.user.dto.UserResponse;
import com.hiresphere.user.entity.Role;
import com.hiresphere.user.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupportTicketServiceTest {

    @Mock private SupportTicketRepository repository;
    @Mock private UserService userService;
    @Mock private EmailService emailService;

    private SupportTicketService service;

    @BeforeEach
    void setUp() {
        service = new SupportTicketService(repository, userService, emailService);
    }

    @Test
    void createTicket_generatesTicketCodeAndSendsAckEmail() throws Exception {
        when(userService.getById(10L)).thenReturn(
                new UserResponse(10L, "Vikram Rao", "vikram@nexgrid.dev", Role.RECRUITER, true));
        when(repository.saveAndFlush(any(SupportTicket.class))).thenAnswer(inv -> {
            SupportTicket t = inv.getArgument(0);
            t.setId(5L);
            return t;
        });
        when(repository.save(any(SupportTicket.class))).thenAnswer(inv -> inv.getArgument(0));

        SupportTicketDto dto = service.createTicket(10L,
                new CreateTicketRequest("hidden_job_appeal", "high", "Appeal hidden SRE job", "We updated the salary range cleanly."));

        assertThat(dto.ticketCode()).isEqualTo("HS-1005");
        assertThat(dto.status()).isEqualTo("OPEN");
        assertThat(dto.priority()).isEqualTo("HIGH");
        verify(emailService).sendRawHtml(eq("vikram@nexgrid.dev"), contains("HS-1005"), any(), eq("support-ticket-received"));
    }

    @Test
    void replyAndUpdate_resolvesTicketSetsTimestampAndEmailsUser() throws Exception {
        SupportTicket existing = new SupportTicket();
        existing.setId(5L);
        existing.setTicketCode("HS-1005");
        existing.setUserId(10L);
        existing.setUserRole("RECRUITER");
        existing.setUserEmail("vikram@nexgrid.dev");
        existing.setUserName("Vikram Rao");
        existing.setCategory("HIDDEN_JOB_APPEAL");
        existing.setSubject("Appeal hidden SRE job");
        existing.setDescription("Updated details");

        when(userService.getById(1L)).thenReturn(
                new UserResponse(1L, "Platform Admin", "admin@hiresphere.dev", Role.ADMIN, true));
        when(repository.findById(5L)).thenReturn(Optional.of(existing));
        when(repository.save(any(SupportTicket.class))).thenAnswer(inv -> inv.getArgument(0));

        SupportTicketDto updated = service.replyAndUpdate(1L, 5L,
                new AdminReplyRequest("RESOLVED", "Verified and unhid your posting."));

        assertThat(updated.status()).isEqualTo(SupportTicketStatus.RESOLVED.name());
        assertThat(updated.resolvedAt()).isNotNull();
        assertThat(updated.resolvedByEmail()).isEqualTo("admin@hiresphere.dev");
        verify(emailService).sendRawHtml(eq("vikram@nexgrid.dev"), contains("RESOLVED"), any(), eq("support-ticket-reply"));
    }

    @Test
    void replyAndUpdate_rejectsInvalidStatus() {
        assertThatThrownBy(() -> service.replyAndUpdate(1L, 5L,
                new AdminReplyRequest("INVALID_STATE", "Note")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("Invalid ticket status");
    }

    @Test
    void replyAndUpdate_throwsNotFoundForMissingTicket() {
        when(userService.getById(1L)).thenReturn(
                new UserResponse(1L, "Platform Admin", "admin@hiresphere.dev", Role.ADMIN, true));
        when(repository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replyAndUpdate(1L, 999L,
                new AdminReplyRequest("RESOLVED", "Closing ticket")))
                .isInstanceOf(AppException.class)
                .hasMessageContaining("not found");
    }
}
