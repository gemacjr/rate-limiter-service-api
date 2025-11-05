package com.swiftbeard.rate_limiter_service_api.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

/**
 * Configuration properties for rate limiter service.
 * Allows flexible configuration per endpoint or globally.
 */
@Configuration
@ConfigurationProperties(prefix = "rate-limiter")
@Data
public class RateLimiterProperties {

    /**
     * Whether rate limiting is enabled globally
     */
    private boolean enabled = true;

    /**
     * Default algorithm to use: TOKEN_BUCKET or SLIDING_WINDOW
     */
    private String defaultAlgorithm = "TOKEN_BUCKET";

    /**
     * Default rate limit (requests per window)
     */
    private int defaultLimit = 100;

    /**
     * Default time window in seconds
     */
    private int defaultWindowSeconds = 60;

    /**
     * Redis key prefix for rate limiter data
     */
    private String redisKeyPrefix = "rate_limiter";

    /**
     * TTL for Redis keys in seconds (for cleanup)
     */
    private long redisKeyTtl = 3600;

    /**
     * Whether to include rate limit info in response headers
     */
    private boolean includeHeaders = true;

    /**
     * Custom configurations per endpoint pattern
     * Key: endpoint pattern (e.g., "/api/users/**")
     * Value: endpoint-specific configuration
     */
    private Map<String, EndpointConfig> endpoints = new HashMap<>();

    @Data
    public static class EndpointConfig {
        private String algorithm;
        private int limit;
        private int windowSeconds;
        private boolean enabled = true;

        /**
         * Optional: key resolver strategy (IP, USER, API_KEY, CUSTOM)
         */
        private String keyResolver = "IP";

        /**
         * Optional: burst capacity for token bucket (if not set, defaults to limit)
         */
        private Integer burstCapacity;

        /**
         * Optional: refill rate for token bucket (tokens per second)
         */
        private Double refillRate;
    }
}
