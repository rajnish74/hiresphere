package com.hiresphere.ratelimit;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RateLimitPolicy {

    AUTH(10, 60, KeyScope.IP), // 10 requests per minute
    AI(100, 60, KeyScope.USER), // 100 requests per minute
    CODE_EXEC(10, 60, KeyScope.USER), // 10 requests per minute
    WRITE(30, 60, KeyScope.USER),
    PUBLIC(120, 60, KeyScope.IP),
    HEAVY_AI(6, 60, KeyScope.USER); // 30 requests per minute


    public enum KeyScope {
        IP,
        USER
    }

    private final int maxRequests;
    private final int windowSeconds;
    private final KeyScope keyScope;
}
