package com.swiftbeard.rate_limiter_service_api.service;

import com.swiftbeard.rate_limiter_service_api.model.RateLimitAlgorithm;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import com.swiftbeard.rate_limiter_service_api.service.impl.SlidingWindowRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SlidingWindowRateLimiterTest {

    @Autowired
    private SlidingWindowRateLimiter rateLimiter;

    @Autowired
    private StringRedisTemplate redisTemplate;

    private RateLimitConfig config;

    @BeforeEach
    void setUp() {
        // Clean up Redis before each test
        redisTemplate.getConnectionFactory().getConnection().flushDb();

        // Default config: 5 requests per 10 seconds
        config = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.SLIDING_WINDOW)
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
            assertThat(result.getAlgorithm()).isEqualTo(RateLimitAlgorithm.SLIDING_WINDOW);
        }
    }

    @Test
    void testBlockRequestOverLimit() {
        String key = "test-user-2";

        // Make 5 requests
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
    void testSlidingWindowBehavior() throws InterruptedException {
        String key = "test-user-3";

        // Config: 3 requests per 5 seconds
        RateLimitConfig shortConfig = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.SLIDING_WINDOW)
                .limit(3)
                .windowSeconds(5)
                .build();

        // Make 3 requests
        for (int i = 0; i < 3; i++) {
            rateLimiter.tryConsume(key, shortConfig);
        }

        // Should be blocked
        RateLimitResult result = rateLimiter.tryConsume(key, shortConfig);
        assertThat(result.isAllowed()).isFalse();

        // Wait for window to slide (6 seconds)
        Thread.sleep(6000);

        // Should allow requests again after window passes
        result = rateLimiter.tryConsume(key, shortConfig);
        assertThat(result.isAllowed()).isTrue();
    }

    @Test
    void testPreciseRateLimiting() throws InterruptedException {
        String key = "test-user-4";

        // Config: 2 requests per 3 seconds
        RateLimitConfig preciseConfig = RateLimitConfig.builder()
                .algorithm(RateLimitAlgorithm.SLIDING_WINDOW)
                .limit(2)
                .windowSeconds(3)
                .build();

        // Make 2 requests at t=0
        rateLimiter.tryConsume(key, preciseConfig);
        rateLimiter.tryConsume(key, preciseConfig);

        // Should be blocked at t=0
        RateLimitResult result = rateLimiter.tryConsume(key, preciseConfig);
        assertThat(result.isAllowed()).isFalse();

        // Wait 2 seconds (t=2)
        Thread.sleep(2000);

        // Still should be blocked (requests at t=0 still in window)
        result = rateLimiter.tryConsume(key, preciseConfig);
        assertThat(result.isAllowed()).isFalse();

        // Wait another 1.5 seconds (t=3.5)
        Thread.sleep(1500);

        // Now should be allowed (requests at t=0 are outside window)
        result = rateLimiter.tryConsume(key, preciseConfig);
        assertThat(result.isAllowed()).isTrue();
    }

    @Test
    void testReset() {
        String key = "test-user-5";

        // Make 5 requests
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

        // Make 5 requests for key1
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

    @Test
    void testRemainingCount() {
        String key = "test-user-8";

        // First request
        RateLimitResult result = rateLimiter.tryConsume(key, config);
        assertThat(result.getRemaining()).isEqualTo(4);

        // Second request
        result = rateLimiter.tryConsume(key, config);
        assertThat(result.getRemaining()).isEqualTo(3);

        // Third request
        result = rateLimiter.tryConsume(key, config);
        assertThat(result.getRemaining()).isEqualTo(2);
    }
}
