package com.hiresphere.mockinterview.controller;

import com.hiresphere.common.dto.ApiResponse;
import com.hiresphere.mockinterview.dto.MockDeliveryAnalyticsDto;
import com.hiresphere.mockinterview.dto.MockInterviewSessionResponse;
import com.hiresphere.mockinterview.dto.StartMockInterviewRequest;
import com.hiresphere.mockinterview.dto.SubmitMockAnswerRequest;
import com.hiresphere.mockinterview.service.MockDeliveryAnalyticsService;
import com.hiresphere.mockinterview.service.MockInterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "AI Mock Interview", description = "Interactive multi-turn AI mock interview simulator for candidates")
@RestController
@RequestMapping("/api/v1/candidates/me/mock-interviews")
@PreAuthorize("hasRole('CANDIDATE')")
@RequiredArgsConstructor
public class CandidateMockInterviewController {

    private final MockInterviewService service;
    private final MockDeliveryAnalyticsService deliveryAnalyticsService;

    @Operation(summary = "Start a new 5-question AI mock interview session")
    @PostMapping("/start")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<MockInterviewSessionResponse> start(@AuthenticationPrincipal Jwt jwt,
                                                           @Valid @RequestBody StartMockInterviewRequest request) {
        return ApiResponse.ok("Mock interview started", service.start(Long.valueOf(jwt.getSubject()), request));
    }

    @Operation(summary = "Submit an answer for a question and get instant AI scoring & feedback")
    @PostMapping("/{sessionId}/turns/{turnNumber}/answer")
    public ApiResponse<MockInterviewSessionResponse> submitAnswer(@AuthenticationPrincipal Jwt jwt,
                                                                  @PathVariable Long sessionId,
                                                                  @PathVariable int turnNumber,
                                                                  @Valid @RequestBody SubmitMockAnswerRequest request) {
        return ApiResponse.ok(service.submitAnswer(Long.valueOf(jwt.getSubject()), sessionId, turnNumber, request.answer()));
    }

    @Operation(summary = "List candidate's past mock interview sessions")
    @GetMapping
    public ApiResponse<List<MockInterviewSessionResponse>> listMine(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(service.listMine(Long.valueOf(jwt.getSubject())));
    }

    @Operation(summary = "Get a specific mock interview session with all turns and feedback")
    @GetMapping("/{sessionId}")
    public ApiResponse<MockInterviewSessionResponse> getMine(@AuthenticationPrincipal Jwt jwt,
                                                             @PathVariable Long sessionId) {
        return ApiResponse.ok(service.getMine(Long.valueOf(jwt.getSubject()), sessionId));
    }

    @Operation(summary = "Get speech delivery, filler-word, hedging & conciseness analytics for a mock session")
    @GetMapping("/{sessionId}/delivery-analytics")
    public ApiResponse<MockDeliveryAnalyticsDto> deliveryAnalytics(@AuthenticationPrincipal Jwt jwt,
                                                                   @PathVariable Long sessionId) {
        return ApiResponse.ok(deliveryAnalyticsService.analyze(Long.valueOf(jwt.getSubject()), sessionId));
    }
}