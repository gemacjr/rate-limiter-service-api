package com.swiftbeard.rate_limiter_service_api.service.impl;

import com.swiftbeard.rate_limiter_service_api.config.RateLimiterProperties;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitAlgorithm;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitConfig;
import com.swiftbeard.rate_limiter_service_api.model.RateLimitResult;
import com.swiftbeard.rate_limiter_service_api.service.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;

/**
 * Sliding Window Rate Limiter implementation using Redis Sorted Sets.
 * <p>
 * The Sliding Window algorithm works as follows:
 * - Requests are stored in a sorted set with timestamp as score
 * - For each request, we count requests in the current time window
 * - Old requests outside the window are automatically removed
 * - If count is below limit, request is allowed
 * - Provides precise rate limiting without edge cases of fixed windows
 * <p>
 * This implementation uses Redis Lua scripts for atomic operations.
 * <p>
 * Best for: APIs requiring strict and precise rate limits
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SlidingWindowRateLimiter implements RateLimiter {

    private final StringRedisTemplate redisTemplate;
    private final RateLimiterProperties properties;

    // Lua script for atomic sliding window operation
    private static final String SLIDING_WINDOW_SCRIPT = """
            local key = KEYS[1]
            local limit = tonumber(ARGV[1])
            local window = tonumber(ARGV[2])
            local now = tonumber(ARGV[3])
            local ttl = tonumber(ARGV[4])

            -- Calculate window start time
            local window_start = now - (window * 1000)

            -- Remove old entries outside the window
            redis.call('ZREMRANGEBYSCORE', key, 0, window_start)

            -- Count current requests in window
            local current = redis.call('ZCARD', key)

            local allowed = 0
            local remaining = limit - current

            -- Check if under limit
            if current < limit then
                -- Add current request with unique score (timestamp + microseconds)
                redis.call('ZADD', key, now, now .. ':' .. redis.call('INCR', key .. ':counter'))
                allowed = 1
                remaining = limit - current - 1
            end

            -- Set expiration
            redis.call('EXPIRE', key, ttl)

            -- Get oldest request in current window for reset calculation
            local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
            local oldest_timestamp = 0
            if #oldest > 0 then
                oldest_timestamp = tonumber(oldest[2])
            end

            return {allowed, remaining, oldest_timestamp, current}
            """;

    private final DefaultRedisScript<Long> slidingWindowScript = new DefaultRedisScript<>(
            SLIDING_WINDOW_SCRIPT.replace("\n", " "),
            Long.class
    );

    @Override
    public RateLimitResult tryConsume(String key, RateLimitConfig config) {
        String redisKey = buildRedisKey(key);
        long now = System.currentTimeMillis();

        try {
            // Execute Lua script atomically
            Long result = redisTemplate.execute(
                    slidingWindowScript,
                    Collections.singletonList(redisKey),
                    String.valueOf(config.getLimit()),
                    String.valueOf(config.getWindowSeconds()),
                    String.valueOf(now),
                    String.valueOf(properties.getRedisKeyTtl())
            );

            if (result != null && result > 0) {
                // Request allowed
                long remaining = getRemaining(redisKey, config);
                long resetAfter = calculateResetTime(redisKey, config, now);

                return RateLimitResult.allowed(
                        config.getLimit(),
                        remaining,
                        resetAfter,
                        RateLimitAlgorithm.SLIDING_WINDOW
                );
            } else {
                // Request denied
                long retryAfter = calculateRetryAfter(redisKey, config, now);
                return RateLimitResult.denied(
                        config.getLimit(),
                        retryAfter,
                        RateLimitAlgorithm.SLIDING_WINDOW
                );
            }
        } catch (Exception e) {
            log.error("Error executing sliding window rate limiter for key: {}", redisKey, e);
            // Fail open - allow request if Redis is down
            return RateLimitResult.allowed(
                    config.getLimit(),
                    config.getLimit(),
                    config.getWindowSeconds(),
                    RateLimitAlgorithm.SLIDING_WINDOW
            );
        }
    }

    @Override
    public void reset(String key) {
        String redisKey = buildRedisKey(key);
        try {
            redisTemplate.delete(redisKey);
            redisTemplate.delete(redisKey + ":counter");
            log.debug("Reset rate limit for key: {}", redisKey);
        } catch (Exception e) {
            log.error("Error resetting rate limit for key: {}", redisKey, e);
        }
    }

    private long getRemaining(String redisKey, RateLimitConfig config) {
        try {
            Long current = redisTemplate.opsForZSet().zCard(redisKey);
            if (current == null) {
                return config.getLimit();
            }
            return Math.max(0, config.getLimit() - current);
        } catch (Exception e) {
            log.warn("Error getting remaining requests for key: {}", redisKey, e);
            return 0;
        }
    }

    private long calculateResetTime(String redisKey, RateLimitConfig config, long now) {
        try {
            // Get the oldest request in the window
            var oldestEntries = redisTemplate.opsForZSet()
                    .rangeWithScores(redisKey, 0, 0);

            if (oldestEntries != null && !oldestEntries.isEmpty()) {
                var oldest = oldestEntries.iterator().next();
                Double oldestScore = oldest.getScore();
                if (oldestScore != null) {
                    long oldestTimestamp = oldestScore.longValue();
                    long windowEnd = oldestTimestamp + (config.getWindowSeconds() * 1000L);
                    long resetAfter = (windowEnd - now) / 1000;
                    return Math.max(1, resetAfter);
                }
            }

            return config.getWindowSeconds();
        } catch (Exception e) {
            log.warn("Error calculating reset time for key: {}", redisKey, e);
            return config.getWindowSeconds();
        }
    }

    private long calculateRetryAfter(String redisKey, RateLimitConfig config, long now) {
        // Same as reset time - wait until oldest request leaves the window
        return calculateResetTime(redisKey, config, now);
    }

    private String buildRedisKey(String key) {
        return String.format("%s:sliding_window:%s",
                properties.getRedisKeyPrefix(),
                key);
    }
}
