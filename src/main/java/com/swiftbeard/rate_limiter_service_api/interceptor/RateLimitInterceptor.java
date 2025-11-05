package com.swiftbeard.rate_limiter_service_api.interceptor;

import com.swiftbeard.rate_limiter_service_api.annotation.RateLimit;
import com.swiftbeard.rate_limiter_service_api.config.RateLimiterProperties;
import com.swiftbeard.rate_limiter_service_api.exception.RateLimitExceededException;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitAlgorithm;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import com.swiftbeard.rate_limiter_service_api.resolver.RateLimitKeyResolver;
import com.swiftbeard.rate_limiter_service_api.service.RateLimiterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Interceptor that applies rate limiting to controller methods
 * annotated with @RateLimit.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiterService rateLimiterService;
    private final RateLimitKeyResolver keyResolver;
    private final RateLimiterProperties properties;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!properties.isEnabled()) {
            return true;
        }

        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        // Check for @RateLimit annotation on method or class
        RateLimit rateLimit = handlerMethod.getMethodAnnotation(RateLimit.class);
        if (rateLimit == null) {
            rateLimit = handlerMethod.getBeanType().getAnnotation(RateLimit.class);
        }

        if (rateLimit == null || rateLimit.disabled()) {
            return true;
        }

        // Resolve rate limit key
        String key = keyResolver.resolveKey(request, rateLimit.keyResolver(), rateLimit.keyExpression());

        // Build configuration
        RateLimitConfig config = buildConfig(rateLimit);

        // Check rate limit
        RateLimitResult result = rateLimiterService.checkRateLimit(key, config);

        // Add headers if enabled
        if (properties.isIncludeHeaders()) {
            addRateLimitHeaders(response, result);
        }

        // Throw exception if rate limit exceeded
        if (!result.isAllowed()) {
            log.debug("Rate limit exceeded for key: {} with config: {}", key, config);
            throw new RateLimitExceededException(result);
        }

        log.debug("Rate limit check passed for key: {} - remaining: {}/{}",
                key, result.getRemaining(), result.getLimit());
        return true;
    }

    /**
     * Build rate limit configuration from annotation
     */
    private RateLimitConfig buildConfig(RateLimit rateLimit) {
        RateLimitAlgorithm algorithm;
        try {
            algorithm = RateLimitAlgorithm.valueOf(rateLimit.algorithm().toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Invalid algorithm: {}, using TOKEN_BUCKET", rateLimit.algorithm());
            algorithm = RateLimitAlgorithm.TOKEN_BUCKET;
        }

        RateLimitConfig.RateLimitConfigBuilder builder = RateLimitConfig.builder()
                .algorithm(algorithm)
                .limit(rateLimit.limit())
                .windowSeconds(rateLimit.windowSeconds());

        // Add optional parameters for token bucket
        if (rateLimit.burstCapacity() > 0) {
            builder.burstCapacity(rateLimit.burstCapacity());
        }

        if (rateLimit.refillRate() > 0) {
            builder.refillRate(rateLimit.refillRate());
        }

        return builder.build();
    }

    /**
     * Add rate limit information to response headers
     */
    private void addRateLimitHeaders(HttpServletResponse response, RateLimitResult result) {
        response.setHeader("X-RateLimit-Limit", String.valueOf(result.getLimit()));
        response.setHeader("X-RateLimit-Remaining", String.valueOf(result.getRemaining()));
        response.setHeader("X-RateLimit-Reset", String.valueOf(result.getResetAfterSeconds()));

        if (!result.isAllowed() && result.getRetryAfterSeconds() != null) {
            response.setHeader("Retry-After", String.valueOf(result.getRetryAfterSeconds()));
        }
    }
}
