package com.swiftbeard.rate_limiter_service_api.exception;

import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Global exception handler for rate limit exceptions
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<Map<String, Object>> handleRateLimitExceeded(RateLimitExceededException ex) {
        RateLimitResult result = ex.getRateLimitResult();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("error", "Too Many Requests");
        body.put("message", "Rate limit exceeded. Please try again later.");
        body.put("limit", result.getLimit());
        body.put("remaining", result.getRemaining());
        body.put("resetAfterSeconds", result.getResetAfterSeconds());

        if (result.getRetryAfterSeconds() != null) {
            body.put("retryAfterSeconds", result.getRetryAfterSeconds());
        }

        log.debug("Rate limit exceeded: {}", body);

        return ResponseEntity
                .status(HttpStatus.TOO_MANY_REQUESTS)
                .header("X-RateLimit-Limit", String.valueOf(result.getLimit()))
                .header("X-RateLimit-Remaining", String.valueOf(result.getRemaining()))
                .header("X-RateLimit-Reset", String.valueOf(result.getResetAfterSeconds()))
                .header("Retry-After", String.valueOf(result.getRetryAfterSeconds()))
                .body(body);
    }
}
