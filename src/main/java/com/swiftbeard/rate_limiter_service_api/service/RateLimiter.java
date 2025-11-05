package com.swiftbeard.rate_limiter_service_api.service;

import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;

/**
 * Interface for rate limiting algorithms
 */
public interface RateLimiter {

    /**
     * Check if a request is allowed under the rate limit
     *
     * @param key    Unique identifier for the rate limit (e.g., user ID, IP address)
     * @param config Rate limit configuration
     * @return Result indicating if request is allowed and limit information
     */
    RateLimitResult tryConsume(String key, RateLimitConfig config);

    /**
     * Reset the rate limit for a specific key
     *
     * @param key Unique identifier for the rate limit
     */
    void reset(String key);
}
