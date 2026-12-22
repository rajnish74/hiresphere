package com.hiresphere.ratelimit;

import com.hiresphere.common.exception.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Locale;

@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RedisSlidingWindowLimiter limiter;
    @Value("${app.rate-limit.trusted-proxy-hops:0}")
    private int trustedProxyHops = 0;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        RateLimit annotation = method.getMethodAnnotation(RateLimit.class);
        if (annotation == null) {
            annotation = method.getBeanType().getAnnotation(RateLimit.class);
        }
        if (annotation == null) {
            return true;
        }

        RateLimitPolicy policy = annotation.value();
        String identity = resolveIdentity(request, policy);
        String redisKey = "rl:" + policy.name().toLowerCase(Locale.ROOT) + ":" + identity;
        RedisSlidingWindowLimiter.Decision decision = limiter.check(redisKey, policy);

        response.setHeader("X-RateLimit-Limit", String.valueOf(decision.limit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(decision.remainingTokens()));

        if (!decision.allowed()) {
            response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
            throw new AppException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded. Try again in " + decision.retryAfterSeconds() + " seconds."
            );
        }
        return true;
    }

    private String resolveIdentity(HttpServletRequest request, RateLimitPolicy policy) {
        if (policy.getKeyScope() == RateLimitPolicy.KeyScope.USER) {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.getPrincipal() instanceof Jwt jwt && jwt.getSubject() != null) {
                return "user:" + jwt.getSubject();
            }
        }
        return "ip:" + extractClientIp(request);
    }

    private String extractClientIp(HttpServletRequest request) {
        return ClientIpResolver.resolve(
                request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustedProxyHops);
    }
}