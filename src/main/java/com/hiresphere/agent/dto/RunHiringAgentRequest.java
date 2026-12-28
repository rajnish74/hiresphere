package com.hiresphere.agent.dto;

public record RunHiringAgentRequest(
        Long jobId,
        String goal,
        Integer maxCandidates
) {}
