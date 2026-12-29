package com.hiresphere.agent.controller;

import com.hiresphere.agent.dto.ApproveDraftRequest;
import com.hiresphere.agent.dto.HiringAgentResponse;
import com.hiresphere.agent.dto.HiringAgentResponse.SendConfirmation;
import com.hiresphere.agent.dto.RunHiringAgentRequest;
import com.hiresphere.agent.service.HiringAgentService;
import com.hiresphere.common.dto.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import com.hiresphere.ratelimit.RateLimit;
import com.hiresphere.ratelimit.RateLimitPolicy;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Recruiter Hiring Agent", description = "Bounded 3-step Agentic Hiring Workflow with Human-in-the-Loop approval")
@RestController
@RequestMapping("/api/v1/recruiter/agent")
@PreAuthorize("hasRole('RECRUITER')")
@RequiredArgsConstructor
public class HiringAgentController {

    private final HiringAgentService agentService;

    @Operation(summary = "Run bounded 3-step hiring agent (Retrieve -> Evaluate -> Propose Outreach Drafts)")
    @RateLimit(RateLimitPolicy.HEAVY_AI)
    @PostMapping("/run")
    public ApiResponse<HiringAgentResponse> run(@AuthenticationPrincipal Jwt jwt,
                                                @RequestBody(required = false) RunHiringAgentRequest req) {
        RunHiringAgentRequest safeReq = req != null ? req : new RunHiringAgentRequest(null, null, 3);
        return ApiResponse.ok(agentService.runWorkflow(Long.valueOf(jwt.getSubject()), safeReq));
    }

    @Operation(summary = "Human-in-the-Loop approval: send a reviewed outreach draft to the candidate")
    @RateLimit(RateLimitPolicy.WRITE)
    @PostMapping("/approve-send")
    public ApiResponse<SendConfirmation> approveAndSend(@AuthenticationPrincipal Jwt jwt,
                                                        @Valid @RequestBody ApproveDraftRequest req) {
        return ApiResponse.ok("Outreach approved and sent",
                agentService.approveAndSend(Long.valueOf(jwt.getSubject()), req));
    }
}
