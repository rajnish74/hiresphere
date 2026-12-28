package com.hiresphere.support.service;

import com.hiresphere.common.exception.AppException;
import com.hiresphere.notification.service.EmailService;
import com.hiresphere.support.dto.*;
import com.hiresphere.support.entity.SupportPriority;
import com.hiresphere.support.entity.SupportTicket;
import com.hiresphere.support.entity.SupportTicketStatus;
import com.hiresphere.support.repository.SupportTicketRepository;
import com.hiresphere.user.dto.UserResponse;
import com.hiresphere.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class SupportTicketService {

    private final SupportTicketRepository repository;
    private final UserService userService;
    private final EmailService emailService;

    @Transactional
    public SupportTicketDto createTicket(Long userId, CreateTicketRequest req) {
        UserResponse user = userService.getById(userId);
        SupportTicket ticket = new SupportTicket();
        ticket.setTicketCode("HS-TMP-" + System.nanoTime());
        ticket.setUserId(user.id());
        ticket.setUserRole(user.role().name());
        ticket.setUserEmail(user.email());
        ticket.setUserName(user.fullName());
        ticket.setCategory(req.category().trim().toUpperCase());
        ticket.setPriority(parsePriority(req.priority()));
        ticket.setSubject(req.subject().trim());
        ticket.setDescription(req.description().trim());
        ticket.setStatus(SupportTicketStatus.OPEN);

        SupportTicket saved = repository.saveAndFlush(ticket);
        saved.setTicketCode("HS-" + (1000 + saved.getId()));
        saved = repository.save(saved);

        SupportTicketDto dto = SupportTicketDto.from(saved);
        sendAcknowledgementEmail(dto);
        return dto;
    }

    @Transactional(readOnly = true)
    public List<SupportTicketDto> listMyTickets(Long userId) {
        return repository.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(SupportTicketDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminSupportOverview listAdminOverview(String statusFilter) {
        long open = repository.countByStatus(SupportTicketStatus.OPEN);
        long inProg = repository.countByStatus(SupportTicketStatus.IN_PROGRESS);
        long resolved = repository.countByStatusIn(Set.of(SupportTicketStatus.RESOLVED, SupportTicketStatus.CLOSED));

        List<SupportTicket> rows;
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            rows = repository.findTop100ByStatusOrderByCreatedAtDesc(parseStatus(statusFilter));
        } else {
            rows = repository.findTop100ByOrderByCreatedAtDesc();
        }
        return new AdminSupportOverview(open, inProg, resolved,
                rows.stream().map(SupportTicketDto::from).toList());
    }

    @Transactional
    public SupportTicketDto replyAndUpdate(Long adminUserId, Long ticketId, AdminReplyRequest req) {
        SupportTicketStatus nextStatus = parseStatus(req.status());
        UserResponse admin = userService.getById(adminUserId);
        SupportTicket ticket = repository.findById(ticketId)
                .orElseThrow(() -> new AppException(HttpStatus.NOT_FOUND, "Support ticket not found"));

        ticket.applyAdminReply(nextStatus, req.adminReply().trim(), admin.email());
        SupportTicketDto dto = SupportTicketDto.from(repository.save(ticket));
        sendReplyEmail(dto);
        return dto;
    }

    private SupportPriority parsePriority(String raw) {
        if (raw == null || raw.isBlank()) return SupportPriority.NORMAL;
        try {
            return SupportPriority.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return SupportPriority.NORMAL;
        }
    }

    private SupportTicketStatus parseStatus(String raw) {
        try {
            return SupportTicketStatus.valueOf(raw.trim().toUpperCase());
        } catch (Exception e) {
            throw new AppException(HttpStatus.BAD_REQUEST, "Invalid ticket status: " + raw);
        }
    }

    private void sendAcknowledgementEmail(SupportTicketDto t) {
        try {
            String html = "<p>Hi <strong>" + esc(t.userName()) + "</strong>,</p>"
                    + "<p>We received your support request <strong>" + esc(t.ticketCode()) + "</strong>.</p>"
                    + "<p><strong>Category:</strong> " + esc(t.category()) + "<br/>"
                    + "<strong>Priority:</strong> " + esc(t.priority()) + "<br/>"
                    + "<strong>Subject:</strong> " + esc(t.subject()) + "</p>"
                    + "<p>Our HireSphere Support Team will review it and respond shortly.</p>";
            emailService.sendRawHtml(t.userEmail(), "[" + t.ticketCode() + "] Support Ticket Received: " + t.subject(),
                    html, "support-ticket-received");
        } catch (Exception e) {
            log.warn("Ticket ack email failed for {}: {}", t.ticketCode(), e.getMessage());
        }
    }

    private void sendReplyEmail(SupportTicketDto t) {
        try {
            String replyHtml = esc(t.adminReply()).replace(String.valueOf((char) 10), "<br/>");
            String html = "<p>Hi <strong>" + esc(t.userName()) + "</strong>,</p>"
                    + "<p>Your support ticket <strong>" + esc(t.ticketCode()) + "</strong> has been updated.</p>"
                    + "<p><strong>Status:</strong> " + esc(t.status()) + "<br/>"
                    + "<strong>Subject:</strong> " + esc(t.subject()) + "</p>"
                    + "<p><strong>Support Team Response:</strong></p>"
                    + "<blockquote>" + replyHtml + "</blockquote>";
            emailService.sendRawHtml(t.userEmail(), "[" + t.ticketCode() + "] Ticket " + t.status() + ": " + t.subject(),
                    html, "support-ticket-reply");
        } catch (Exception e) {
            log.warn("Ticket reply email failed for {}: {}", t.ticketCode(), e.getMessage());
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
