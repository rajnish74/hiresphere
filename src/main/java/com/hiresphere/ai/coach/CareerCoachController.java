package com.hiresphere.ai.coach;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "AI Career Coach", description = "Profile-aware multi-turn career coach for candidates")
@RestController
@RequestMapping("/api/v1/candidates/me/ai/coach")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CareerCoachController {

    private final CareerCoachService coachService;
    private final CareerCoachStreamService streamService;

    public record SendMessageRequest(@NotBlank @Size(max = 1500) String message) {
    }

    @Operation(summary = "Load recent career coach chat history")
    @GetMapping("/messages")
    public ApiResponse<List<CareerCoachService.MessageDto>> history(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(coachService.getHistory(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Send a message to the AI Career Coach")
    @RateLimit(RateLimitPolicy.AI)
    @PostMapping("/messages")
    public ApiResponse<CareerCoachService.ChatTurnResponse> send(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SendMessageRequest request) {
        return ApiResponse.ok(coachService.chat(Long.valueOf(jwt.getSubject()), request.message()));
    }

    @Operation(summary = "Clear career coach conversation history")
    @DeleteMapping("/messages")
    public ApiResponse<Void> clear(@AuthenticationPrincipal Jwt jwt) {
        coachService.clearHistory(Long.valueOf(jwt.getSubject()));
        return ApiResponse.ok("Chat cleared", null);
    }

    @Operation(summary = "Stream a reply from the AI Career Coach via SSE")
    @RateLimit(RateLimitPolicy.AI)
    @PostMapping(value = "/messages/stream", produces = org.springframework.http.MediaType.TEXT_EVENT_STREAM_VALUE)
    public org.springframework.web.servlet.mvc.method.annotation.SseEmitter stream(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SendMessageRequest request) {
        return streamService.streamChat(Long.valueOf(jwt.getSubject()), request.message());
    }
}