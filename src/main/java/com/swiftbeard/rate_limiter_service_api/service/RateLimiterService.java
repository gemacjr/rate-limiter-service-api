package com.swiftbeard.rate_limiter_service_api.service;

import com.swiftbeard.rate_limiter_service_api.config.RateLimiterProperties;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitAlgorithm;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import com.swiftbeard.rate_limiter_service_api.service.impl.SlidingWindowRateLimiter;
import com.swiftbeard.rate_limiter_service_api.service.impl.TokenBucketRateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Facade service for rate limiting.
 * Provides a unified interface and selects the appropriate algorithm.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimiterService {

    private final TokenBucketRateLimiter tokenBucketRateLimiter;
    private final SlidingWindowRateLimiter slidingWindowRateLimiter;
    private final RateLimiterProperties properties;

    /**
     * Check if a request is allowed using default configuration
     *
     * @param key Unique identifier for the rate limit
     * @return Result indicating if request is allowed
     */
    public RateLimitResult checkRateLimit(String key) {
        RateLimitConfig config = getDefaultConfig();
        return checkRateLimit(key, config);
    }

    /**
     * Check if a request is allowed using custom configuration
     *
     * @param key    Unique identifier for the rate limit
     * @param config Rate limit configuration
     * @return Result indicating if request is allowed
     */
    public RateLimitResult checkRateLimit(String key, RateLimitConfig config) {
        if (!properties.isEnabled()) {
            log.debug("Rate limiting is disabled");
            return RateLimitResult.allowed(
                    config.getLimit(),
                    config.getLimit(),
                    config.getWindowSeconds(),
                    config.getAlgorithm()
            );
        }

        RateLimiter limiter = selectLimiter(config.getAlgorithm());
        return limiter.tryConsume(key, config);
    }

    /**
     * Check if a request is allowed for a specific endpoint pattern
     *
     * @param key             Unique identifier for the rate limit
     * @param endpointPattern Endpoint pattern (e.g., "/api/users/**")
     * @return Result indicating if request is allowed
     */
    public RateLimitResult checkRateLimitForEndpoint(String key, String endpointPattern) {
        RateLimitConfig config = getConfigForEndpoint(endpointPattern);
        return checkRateLimit(key, config);
    }

    /**
     * Reset rate limit for a specific key
     *
     * @param key Unique identifier for the rate limit
     */
    public void resetRateLimit(String key) {
        tokenBucketRateLimiter.reset(key);
        slidingWindowRateLimiter.reset(key);
        log.info("Reset rate limit for key: {}", key);
    }

    /**
     * Reset rate limit for a specific key using specified algorithm
     *
     * @param key       Unique identifier for the rate limit
     * @param algorithm Algorithm to use
     */
    public void resetRateLimit(String key, RateLimitAlgorithm algorithm) {
        RateLimiter limiter = selectLimiter(algorithm);
        limiter.reset(key);
        log.info("Reset rate limit for key: {} using {}", key, algorithm);
    }

    /**
     * Get configuration for a specific endpoint pattern
     */
    private RateLimitConfig getConfigForEndpoint(String endpointPattern) {
        var endpointConfig = properties.getEndpoints().get(endpointPattern);

        if (endpointConfig != null && endpointConfig.isEnabled()) {
            RateLimitAlgorithm algorithm = parseAlgorithm(endpointConfig.getAlgorithm());

            return RateLimitConfig.builder()
                    .algorithm(algorithm)
                    .limit(endpointConfig.getLimit())
                    .windowSeconds(endpointConfig.getWindowSeconds())
                    .burstCapacity(endpointConfig.getBurstCapacity())
                    .refillRate(endpointConfig.getRefillRate())
                    .build();
        }

        return getDefaultConfig();
    }

    /**
     * Get default configuration
     */
    private RateLimitConfig getDefaultConfig() {
        RateLimitAlgorithm algorithm = parseAlgorithm(properties.getDefaultAlgorithm());

        return RateLimitConfig.builder()
                .algorithm(algorithm)
                .limit(properties.getDefaultLimit())
                .windowSeconds(properties.getDefaultWindowSeconds())
                .build();
    }

    /**
     * Select appropriate rate limiter based on algorithm
     */
    private RateLimiter selectLimiter(RateLimitAlgorithm algorithm) {
        return switch (algorithm) {
            case TOKEN_BUCKET -> tokenBucketRateLimiter;
            case SLIDING_WINDOW -> slidingWindowRateLimiter;
        };
    }

    /**
     * Parse algorithm string to enum
     */
    private RateLimitAlgorithm parseAlgorithm(String algorithmStr) {
        if (algorithmStr == null || algorithmStr.isEmpty()) {
            algorithmStr = properties.getDefaultAlgorithm();
        }

        try {
            return RateLimitAlgorithm.valueOf(algorithmStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            log.warn("Invalid algorithm: {}, using default: {}",
                    algorithmStr, properties.getDefaultAlgorithm());
            return RateLimitAlgorithm.valueOf(properties.getDefaultAlgorithm());
        }
    }
}
