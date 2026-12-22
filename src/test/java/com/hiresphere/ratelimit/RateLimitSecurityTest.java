package com.hiresphere.ratelimit;

import com.hiresphere.common.exception.AppException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.method.HandlerMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RateLimitSecurityTest {

    static class DummyController {
        @RateLimit(RateLimitPolicy.AI)
        public void aiEndpoint() {}

        @RateLimit(RateLimitPolicy.AUTH)
        public void authEndpoint() {}
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldUseUserScopeForUserPolicyAndThrow429WhenDenied() throws Exception {
        RedisSlidingWindowLimiter limiter = mock(RedisSlidingWindowLimiter.class);
        when(limiter.check(eq("rl:ai:user:42"), eq(RateLimitPolicy.AI)))
                .thenReturn(new RedisSlidingWindowLimiter.Decision(false, 100, 0, 27));

        Jwt jwt = Jwt.withTokenValue("tok").header("alg", "none").subject("42").build();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));

        RateLimitInterceptor interceptor = new RateLimitInterceptor(limiter);
        HandlerMethod handler = new HandlerMethod(new DummyController(), DummyController.class.getMethod("aiEndpoint"));
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse res = new MockHttpServletResponse();

        assertThatThrownBy(() -> interceptor.preHandle(req, res, handler))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS));

        assertThat(res.getHeader("X-RateLimit-Limit")).isEqualTo("100");
        assertThat(res.getHeader("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(res.getHeader("Retry-After")).isEqualTo("27");
    }


    @Test
    void shouldUseIpScopeForAuthPolicyEvenWhenAuthenticated() throws Exception {
        RedisSlidingWindowLimiter limiter = mock(RedisSlidingWindowLimiter.class);

        when(limiter.check(
                eq("rl:auth:ip:198.51.100.7"),
                eq(RateLimitPolicy.AUTH)
        )).thenReturn(
                new RedisSlidingWindowLimiter.Decision(true, 10, 9, 0)
        );

        Jwt jwt = Jwt.withTokenValue("tok")
                .header("alg", "none")
                .subject("99")
                .build();

        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(jwt, null));

        RateLimitInterceptor interceptor = new RateLimitInterceptor(limiter);

        HandlerMethod handler = new HandlerMethod(
                new DummyController(),
                DummyController.class.getMethod("authEndpoint")
        );

        MockHttpServletRequest req = new MockHttpServletRequest();

        req.setRemoteAddr("198.51.100.7");
        req.addHeader("X-Forwarded-For", "198.51.100.7, 10.0.0.1");

        MockHttpServletResponse res = new MockHttpServletResponse();

        boolean passed = interceptor.preHandle(req, res, handler);

        assertThat(passed).isTrue();

        verify(limiter).check(
                "rl:auth:ip:198.51.100.7",
                RateLimitPolicy.AUTH
        );
    }


    @Test
    @SuppressWarnings("unchecked")
    void slidingWindowLimiterShouldRespectDeniedDecisionFromRedis() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ObjectProvider<StringRedisTemplate> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(redis);
        when(redis.execute(any(RedisScript.class), anyList(), any(), any(), any(), any()))
                .thenReturn(List.of(0L, 0L, 42L));

        RedisSlidingWindowLimiter limiter = new RedisSlidingWindowLimiter(provider);
        RedisSlidingWindowLimiter.Decision decision = limiter.check("rl:auth:ip:1.2.3.4", RateLimitPolicy.AUTH);

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.remainingTokens()).isZero();
        assertThat(decision.retryAfterSeconds()).isEqualTo(42L);
    }
}