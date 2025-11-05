package com.swiftbeard.rate_limiter_service_api.service;

import com.swiftbeard.rate_limiter_service_api.config.RateLimiterProperties;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitAlgorithm;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import com.swiftbeard.rate_limiter_service_api.service.impl.TokenBucketRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TokenBucketRateLimiterTest {

    @Autowired
    private TokenBucketRateLimiter rateLimiter;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private RateLimitConfig config;

    @BeforeEach
    void setUp() {
        // Clean up Redis before each test
        redisTemplate.getConnectionFactory().getConnection().flushDb();

        // Default config: 5 requests per 10 seconds
        config = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.TOKEN_BUCKET)
                .limit(5)
                .windowSeconds(10)
                .build();
    }

    @Test
    void testAllowRequestsUnderLimit() {
        String key = "test-user-1";

        // Should allow first 5 requests
        for (int i = 0; i < 5; i++) {
            RateLimitResult result = rateLimiter.tryConsume(key, config);
            assertThat(result.isAllowed()).isTrue();
            assertThat(result.getLimit()).isEqualTo(5);
            assertThat(result.getAlgorithm()).isEqualTo(RateLimitAlgorithm.TOKEN_BUCKET);
        }
    }

    @Test
    void testBlockRequestOverLimit() {
        String key = "test-user-2";

        // Consume all tokens
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume(key, config);
        }

        // Next request should be blocked
        RateLimitResult result = rateLimiter.tryConsume(key, config);
        assertThat(result.isAllowed()).isFalse();
        assertThat(result.getRemaining()).isEqualTo(0);
        assertThat(result.getRetryAfterSeconds()).isGreaterThan(0);
    }

    @Test
    void testTokenRefill() throws InterruptedException {
        String key = "test-user-3";

        // Consume all tokens
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume(key, config);
        }

        // Should be blocked
        RateLimitResult result = rateLimiter.tryConsume(key, config);
        assertThat(result.isAllowed()).isFalse();

        // Wait for token refill (2 seconds = 1 token at 0.5 tokens/sec)
        Thread.sleep(2100);

        // Should allow one request after refill
        result = rateLimiter.tryConsume(key, config);
        assertThat(result.isAllowed()).isTrue();
    }

    @Test
    void testBurstCapacity() {
        String key = "test-user-4";

        // Config with burst capacity
        RateLimitConfig burstConfig = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.TOKEN_BUCKET)
                .limit(5)
                .windowSeconds(10)
                .burstCapacity(10)
                .build();

        // Should allow up to burst capacity
        for (int i = 0; i < 10; i++) {
            RateLimitResult result = rateLimiter.tryConsume(key, burstConfig);
            assertThat(result.isAllowed()).isTrue();
        }

        // Next request should be blocked
        RateLimitResult result = rateLimiter.tryConsume(key, burstConfig);
        assertThat(result.isAllowed()).isFalse();
    }

    @Test
    void testReset() {
        String key = "test-user-5";

        // Consume all tokens
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume(key, config);
        }

        // Should be blocked
        RateLimitResult result = rateLimiter.tryConsume(key, config);
        assertThat(result.isAllowed()).isFalse();

        // Reset
        rateLimiter.reset(key);

        // Should allow requests again
        result = rateLimiter.tryConsume(key, config);
        assertThat(result.isAllowed()).isTrue();
    }

    @Test
    void testDifferentKeys() {
        String key1 = "test-user-6";
        String key2 = "test-user-7";

        // Consume all tokens for key1
        for (int i = 0; i < 5; i++) {
            rateLimiter.tryConsume(key1, config);
        }

        // key1 should be blocked
        RateLimitResult result1 = rateLimiter.tryConsume(key1, config);
        assertThat(result1.isAllowed()).isFalse();

        // key2 should still be allowed
        RateLimitResult result2 = rateLimiter.tryConsume(key2, config);
        assertThat(result2.isAllowed()).isTrue();
    }
}
