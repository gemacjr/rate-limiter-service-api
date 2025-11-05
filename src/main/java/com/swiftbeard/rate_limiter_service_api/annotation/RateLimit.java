package com.swiftbeard.rate_limiter_service_api.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Annotation to apply rate limiting to controller methods.
 * <p>
 * Example usage:
 * <pre>
 * {@code
 * @RateLimit(limit = 10, windowSeconds = 60, algorithm = "TOKEN_BUCKET")
 * @GetMapping("/api/resource")
 * public ResponseEntity<?> getResource() {
 *     // method implementation
 * }
 * }
 * </pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /**
     * Maximum number of requests allowed in the time window
     * Default: 100 requests
     */
    int limit() default 100;

    /**
     * Time window in seconds
     * Default: 60 seconds (1 minute)
     */
    int windowSeconds() default 60;

    /**
     * Rate limiting algorithm to use: TOKEN_BUCKET or SLIDING_WINDOW
     * Default: TOKEN_BUCKET
     */
    String algorithm() default "TOKEN_BUCKET";

    /**
     * Key resolver strategy: IP, USER, API_KEY, or CUSTOM
     * Default: IP (uses client IP address)
     */
    String keyResolver() default "IP";

    /**
     * Custom key expression (SpEL) for CUSTOM key resolver
     * Example: "#request.getHeader('X-User-ID')"
     */
    String keyExpression() default "";

    /**
     * Burst capacity for Token Bucket algorithm
     * If not set (value = -1), defaults to limit
     */
    int burstCapacity() default -1;

    /**
     * Refill rate for Token Bucket algorithm (tokens per second)
     * If not set (value = -1), calculated as limit / windowSeconds
     */
    double refillRate() default -1.0;

    /**
     * Whether to skip rate limiting for this endpoint
     * Useful for temporarily disabling rate limits
     */
    boolean disabled() default false;
}
