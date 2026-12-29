package com.hiresphere.support.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.support.dto.AdminReplyRequest;
import com.hiresphere.support.dto.AdminSupportOverview;
import com.hiresphere.support.dto.CreateTicketRequest;
import com.hiresphere.support.dto.SupportTicketDto;
import com.hiresphere.support.service.SupportTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Support Desk", description = "Candidate & Recruiter support tickets and Admin resolution inbox")
@RestController
@RequiredArgsConstructor
public class SupportTicketController {

    private final SupportTicketService supportService;

    @Operation(summary = "Submit a new support ticket (Candidate or Recruiter)")
    @RateLimit(RateLimitPolicy.WRITE)
    @PostMapping("/api/v1/support/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SupportTicketDto> create(@AuthenticationPrincipal Jwt jwt,
                                                @Valid @RequestBody CreateTicketRequest req) {
        return ApiResponse.ok("Support ticket submitted", supportService.createTicket(Long.valueOf(jwt.getSubject()), req));
    }

    @Operation(summary = "List current user support tickets")
    @GetMapping("/api/v1/support/tickets/me")
    public ApiResponse<List<SupportTicketDto>> myTickets(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(supportService.listMyTickets(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "List all platform support tickets (Admin)")
    @GetMapping("/api/v1/admin/support/tickets")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AdminSupportOverview> adminList(@RequestParam(required = false) String status) {
        return ApiResponse.ok(supportService.listAdminOverview(status));
    }

    @Operation(summary = "Reply to and update a support ticket (Admin)")
    @PatchMapping("/api/v1/admin/support/tickets/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<SupportTicketDto> adminReply(@AuthenticationPrincipal Jwt jwt,
                                                    @PathVariable Long id,
                                                    @Valid @RequestBody AdminReplyRequest req) {
        return ApiResponse.ok("Ticket updated and user notified",
                supportService.replyAndUpdate(Long.valueOf(jwt.getSubject()), id, req));
    }
}
