package com.swiftbeard.rate_limiter_service_api.exception;

import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import lombok.Getter;

/**
 * Exception thrown when rate limit is exceeded
 */
@Getter
public class RateLimitExceededException extends RuntimeException {

    private final RateLimitResult rateLimitResult;

    public RateLimitExceededException(RateLimitResult rateLimitResult) {
        super(String.format("Rate limit exceeded. Retry after %d seconds.",
                rateLimitResult.getRetryAfterSeconds()));
        this.rateLimitResult = rateLimitResult;
    }

    public RateLimitExceededException(String message, RateLimitResult rateLimitResult) {
        super(message);
        this.rateLimitResult = rateLimitResult;
    }
}
