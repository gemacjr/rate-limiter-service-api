package com.swiftbeard.rate_limiter_service_api.model;

/**
 * Supported rate limiting algorithms
 */
public enum RateLimitAlgorithm {
    /**
     * Token Bucket algorithm - allows bursts while maintaining average rate
     * Best for: APIs that can handle occasional bursts
     */
    TOKEN_BUCKET,

    /**
     * Sliding Window algorithm - precise rate limiting with smooth distribution
     * Best for: APIs requiring strict rate limits
     */
    SLIDING_WINDOW
}
