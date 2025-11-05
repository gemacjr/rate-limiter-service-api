package com.swiftbeard.rate_limiter_service_api.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Result of a rate limit check
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitResult {

    /**
     * Whether the request is allowed
     */
    private boolean allowed;

    /**
     * Total limit for the time window
     */
    private long limit;

    /**
     * Remaining requests in the current window
     */
    private long remaining;

    /**
     * Seconds until the rate limit resets
     */
    private long resetAfterSeconds;

    /**
     * Current timestamp in milliseconds
     */
    private long timestamp;

    /**
     * Algorithm used for this check
     */
    private RateLimitAlgorithm algorithm;

    /**
     * Optional: retry after seconds (if request is not allowed)
     */
    private Long retryAfterSeconds;

    /**
     * Creates a result for an allowed request
     */
    public static RateLimitResult allowed(long limit, long remaining, long resetAfterSeconds, RateLimitAlgorithm algorithm) {
        return RateLimitResult.builder()
                .allowed(true)
                .limit(limit)
                .remaining(remaining)
                .resetAfterSeconds(resetAfterSeconds)
                .timestamp(System.currentTimeMillis())
                .algorithm(algorithm)
                .build();
    }

    /**
     * Creates a result for a denied request
     */
    public static RateLimitResult denied(long limit, long retryAfterSeconds, RateLimitAlgorithm algorithm) {
        return RateLimitResult.builder()
                .allowed(false)
                .limit(limit)
                .remaining(0)
                .resetAfterSeconds(retryAfterSeconds)
                .retryAfterSeconds(retryAfterSeconds)
                .timestamp(System.currentTimeMillis())
                .algorithm(algorithm)
                .build();
    }
}
