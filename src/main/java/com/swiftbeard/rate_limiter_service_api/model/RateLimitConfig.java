package com.swiftbeard.rate_limiter_service_api.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Configuration for a specific rate limit check
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitConfig {

    /**
     * Algorithm to use for rate limiting
     */
    private RateLimitAlgorithm algorithm;

    /**
     * Maximum number of requests allowed in the time window
     */
    private int limit;

    /**
     * Time window in seconds
     */
    private int windowSeconds;

    /**
     * Burst capacity (only for Token Bucket)
     * If not set, defaults to limit
     */
    private Integer burstCapacity;

    /**
     * Refill rate in tokens per second (only for Token Bucket)
     * If not set, calculated as limit / windowSeconds
     */
    private Double refillRate;

    /**
     * Get effective burst capacity
     */
    public int getEffectiveBurstCapacity() {
        return burstCapacity != null ? burstCapacity : limit;
    }

    /**
     * Get effective refill rate
     */
    public double getEffectiveRefillRate() {
        return refillRate != null ? refillRate : (double) limit / windowSeconds;
    }

    /**
     * Create a default token bucket configuration
     */
    public static RateLimitConfig tokenBucket(int limit, int windowSeconds) {
        return RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.TOKEN_BUCKET)
                .limit(limit)
                .windowSeconds(windowSeconds)
                .build();
    }

    /**
     * Create a default sliding window configuration
     */
    public static RateLimitConfig slidingWindow(int limit, int windowSeconds) {
        return RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.SLIDING_WINDOW)
                .limit(limit)
                .windowSeconds(windowSeconds)
                .build();
    }
}
