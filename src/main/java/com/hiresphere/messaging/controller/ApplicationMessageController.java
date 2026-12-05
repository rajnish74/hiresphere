package com.hiresphere.messaging.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.messaging.dto.ApplicationMessageResponse;
import com.hiresphere.messaging.dto.MessageThreadResponse;
import com.hiresphere.messaging.dto.SendMessageRequest;
import com.hiresphere.messaging.service.ApplicationMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Application Messaging", description = "Live recruiter-candidate direct chat scoped to shortlisted applications")
@RestController
@RequestMapping("/api/v1/applications")
@PreAuthorize("hasAnyRole('RECRUITER', 'CANDIDATE')")
@RequiredArgsConstructor
public class ApplicationMessageController {

    private final ApplicationMessageService messageService;

    @Operation(summary = "Get message thread for an application and mark incoming messages as read")
    @GetMapping("/{applicationId}/messages")
    public ApiResponse<MessageThreadResponse> getThread(@AuthenticationPrincipal Jwt jwt,
                                                        @PathVariable Long applicationId) {
        return ApiResponse.ok(messageService.getThread(userId(jwt), role(jwt), applicationId));
    }

    @Operation(summary = "Send a direct message on a shortlisted/interview/offer application")
    @PostMapping("/{applicationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ApplicationMessageResponse> send(@AuthenticationPrincipal Jwt jwt,
                                                        @PathVariable Long applicationId,
                                                        @Valid @RequestBody SendMessageRequest request) {
        return ApiResponse.ok(messageService.send(userId(jwt), role(jwt), applicationId, request.body()));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    private static String role(Jwt jwt) {
        return String.valueOf(jwt.getClaimAsString("role"));
    }
}