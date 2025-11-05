package com.swiftbeard.rate_limiter_service_api.controller;

import com.swiftbeard.rate_limiter_service_api.annotation.RateLimit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Demo controller showcasing different rate limiting configurations
 */
@Slf4j
@RestController
@RequestMapping("/api/demo")
public class DemoController {

    /**
     * Endpoint with default rate limiting (100 req/min using Token Bucket)
     */
    @RateLimit
    @GetMapping("/default")
    public ResponseEntity<Map<String, Object>> defaultRateLimit() {
        log.info("Default rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with default rate limit (100 req/min, Token Bucket)",
                "timestamp", LocalDateTime.now()
        ));
    }

    /**
     * Endpoint with strict rate limiting (5 req/min using Sliding Window)
     */
    @RateLimit(limit = 5, windowSeconds = 60, algorithm = "SLIDING_WINDOW")
    @GetMapping("/strict")
    public ResponseEntity<Map<String, Object>> strictRateLimit() {
        log.info("Strict rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with strict rate limit (5 req/min, Sliding Window)",
                "timestamp", LocalDateTime.now()
        ));
    }

    /**
     * Endpoint with bursty rate limiting (20 req/min with burst capacity of 50)
     */
    @RateLimit(
            limit = 20,
            windowSeconds = 60,
            algorithm = "TOKEN_BUCKET",
            burstCapacity = 50
    )
    @GetMapping("/bursty")
    public ResponseEntity<Map<String, Object>> burstyRateLimit() {
        log.info("Bursty rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with bursty rate limit (20 req/min, burst: 50, Token Bucket)",
                "timestamp", LocalDateTime.now()
        ));
    }

    /**
     * Endpoint with per-second rate limiting (2 req/sec)
     */
    @RateLimit(limit = 2, windowSeconds = 1, algorithm = "SLIDING_WINDOW")
    @GetMapping("/per-second")
    public ResponseEntity<Map<String, Object>> perSecondRateLimit() {
        log.info("Per-second rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with per-second rate limit (2 req/sec, Sliding Window)",
                "timestamp", LocalDateTime.now()
        ));
    }

    /**
     * Endpoint with user-based rate limiting
     */
    @RateLimit(
            limit = 10,
            windowSeconds = 60,
            algorithm = "TOKEN_BUCKET",
            keyResolver = "USER"
    )
    @GetMapping("/user-based")
    public ResponseEntity<Map<String, Object>> userBasedRateLimit() {
        log.info("User-based rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with user-based rate limit (10 req/min per user, Token Bucket)",
                "timestamp", LocalDateTime.now(),
                "note", "Send X-User-ID header to test per-user limiting"
        ));
    }

    /**
     * Endpoint with API key-based rate limiting
     */
    @RateLimit(
            limit = 100,
            windowSeconds = 3600,
            algorithm = "SLIDING_WINDOW",
            keyResolver = "API_KEY"
    )
    @GetMapping("/api-key-based")
    public ResponseEntity<Map<String, Object>> apiKeyBasedRateLimit() {
        log.info("API key-based rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with API key-based rate limit (100 req/hour per API key, Sliding Window)",
                "timestamp", LocalDateTime.now(),
                "note", "Send X-API-Key header to test per-API-key limiting"
        ));
    }

    /**
     * Endpoint with custom header-based rate limiting
     */
    @RateLimit(
            limit = 20,
            windowSeconds = 60,
            algorithm = "TOKEN_BUCKET",
            keyResolver = "CUSTOM",
            keyExpression = "header:X-Client-ID"
    )
    @GetMapping("/custom-header")
    public ResponseEntity<Map<String, Object>> customHeaderRateLimit() {
        log.info("Custom header rate limit endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success with custom header rate limit (20 req/min per X-Client-ID, Token Bucket)",
                "timestamp", LocalDateTime.now(),
                "note", "Send X-Client-ID header to test custom header limiting"
        ));
    }

    /**
     * Endpoint without rate limiting
     */
    @GetMapping("/unlimited")
    public ResponseEntity<Map<String, Object>> unlimitedEndpoint() {
        log.info("Unlimited endpoint called");
        return ResponseEntity.ok(Map.of(
                "message", "Success - no rate limit applied",
                "timestamp", LocalDateTime.now()
        ));
    }
}
