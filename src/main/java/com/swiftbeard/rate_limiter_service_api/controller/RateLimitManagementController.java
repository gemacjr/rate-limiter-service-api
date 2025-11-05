package com.swiftbeard.rate_limiter_service_api.controller;

import com.swiftbeard.rate_limiter_service_api.model.RateLimitAlgorithm;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import com.swiftbeard.rate_limiter_service_api.service.RateLimiterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Management controller for rate limiter operations.
 * Provides endpoints to check, reset, and test rate limits programmatically.
 */
@Slf4j
@RestController
@RequestMapping("/api/rate-limit")
@RequiredArgsConstructor
public class RateLimitManagementController {

    private final RateLimiterService rateLimiterService;

    /**
     * Check rate limit status for a specific key
     */
    @GetMapping("/check/{key}")
    public ResponseEntity<RateLimitResult> checkRateLimit(
            @PathVariable String key,
            @RequestParam(defaultValue = "100") int limit,
            @RequestParam(defaultValue = "60") int windowSeconds,
            @RequestParam(defaultValue = "TOKEN_BUCKET") String algorithm
    ) {
        log.info("Checking rate limit for key: {}", key);

        RateLimitConfig config = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.valueOf(algorithm.toUpperCase()))
                .limit(limit)
                .windowSeconds(windowSeconds)
                .build();

        RateLimitResult result = rateLimiterService.checkRateLimit(key, config);
        return ResponseEntity.ok(result);
    }

    /**
     * Reset rate limit for a specific key
     */
    @DeleteMapping("/reset/{key}")
    public ResponseEntity<Map<String, Object>> resetRateLimit(@PathVariable String key) {
        log.info("Resetting rate limit for key: {}", key);
        rateLimiterService.resetRateLimit(key);
        return ResponseEntity.ok(Map.of(
                "message", "Rate limit reset successfully",
                "key", key
        ));
    }

    /**
     * Test Token Bucket algorithm
     */
    @PostMapping("/test/token-bucket")
    public ResponseEntity<RateLimitResult> testTokenBucket(
            @RequestParam String key,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "60") int windowSeconds,
            @RequestParam(required = false) Integer burstCapacity,
            @RequestParam(required = false) Double refillRate
    ) {
        log.info("Testing Token Bucket for key: {}", key);

        RateLimitConfig.RateLimitConfigBuilder configBuilder = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.TOKEN_BUCKET)
                .limit(limit)
                .windowSeconds(windowSeconds);

        if (burstCapacity != null) {
            configBuilder.burstCapacity(burstCapacity);
        }
        if (refillRate != null) {
            configBuilder.refillRate(refillRate);
        }

        RateLimitResult result = rateLimiterService.checkRateLimit(key, configBuilder.build());
        return ResponseEntity.ok(result);
    }

    /**
     * Test Sliding Window algorithm
     */
    @PostMapping("/test/sliding-window")
    public ResponseEntity<RateLimitResult> testSlidingWindow(
            @RequestParam String key,
            @RequestParam(defaultValue = "10") int limit,
            @RequestParam(defaultValue = "60") int windowSeconds
    ) {
        log.info("Testing Sliding Window for key: {}", key);

        RateLimitConfig config = RateLimitConfig.slidingWindow(limit, windowSeconds);
        RateLimitResult result = rateLimiterService.checkRateLimit(key, config);
        return ResponseEntity.ok(result);
    }

    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "Rate Limiter Service",
                "algorithms", new String[]{"TOKEN_BUCKET", "SLIDING_WINDOW"}
        ));
    }
}
