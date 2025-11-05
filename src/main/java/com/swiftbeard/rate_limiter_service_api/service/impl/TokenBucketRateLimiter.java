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
import java.util.concurrent.TimeUnit;

/**
 * Token Bucket Rate Limiter implementation using Redis.
 * <p>
 * The Token Bucket algorithm works as follows:
 * - A bucket holds tokens, with a maximum capacity (burst capacity)
 * - Tokens are added to the bucket at a fixed rate (refill rate)
 * - Each request consumes one token
 * - If tokens are available, the request is allowed
 * - If no tokens are available, the request is denied
 * <p>
 * This implementation uses Redis Lua scripts for atomic operations.
 * <p>
 * Best for: APIs that can handle occasional bursts while maintaining an average rate
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBucketRateLimiter implements RateLimiter {

    private final StringRedisTemplate redisTemplate;
    private final RateLimiterProperties properties;

    // Lua script for atomic token bucket operation
    private static final String TOKEN_BUCKET_SCRIPT = """
            local key = KEYS[1]
            local capacity = tonumber(ARGV[1])
            local refill_rate = tonumber(ARGV[2])
            local now = tonumber(ARGV[3])
            local requested = tonumber(ARGV[4])
            local ttl = tonumber(ARGV[5])

            local bucket = redis.call('HMGET', key, 'tokens', 'last_refill')
            local tokens = tonumber(bucket[1])
            local last_refill = tonumber(bucket[2])

            -- Initialize if not exists
            if tokens == nil then
                tokens = capacity
                last_refill = now
            end

            -- Calculate elapsed time and refill tokens
            local elapsed = (now - last_refill) / 1000.0
            tokens = math.min(capacity, tokens + (elapsed * refill_rate))

            local allowed = 0
            local remaining = tokens

            -- Try to consume tokens
            if tokens >= requested then
                tokens = tokens - requested
                remaining = tokens
                allowed = 1
            end

            -- Update bucket state
            redis.call('HMSET', key, 'tokens', tokens, 'last_refill', now)
            redis.call('EXPIRE', key, ttl)

            return {allowed, math.floor(remaining), capacity}
            """;

    private final DefaultRedisScript<Long> tokenBucketScript = new DefaultRedisScript<>(
            TOKEN_BUCKET_SCRIPT.replace("\n", " "),
            Long.class
    );

    @Override
    public RateLimitResult tryConsume(String key, RateLimitConfig config) {
        String redisKey = buildRedisKey(key);
        long now = System.currentTimeMillis();

        int capacity = config.getEffectiveBurstCapacity();
        double refillRate = config.getEffectiveRefillRate();

        try {
            // Execute Lua script atomically
            Long result = redisTemplate.execute(
                    tokenBucketScript,
                    Collections.singletonList(redisKey),
                    String.valueOf(capacity),
                    String.valueOf(refillRate),
                    String.valueOf(now),
                    "1", // requested tokens
                    String.valueOf(properties.getRedisKeyTtl())
            );

            if (result != null && result > 0) {
                // Request allowed
                long remaining = getRemainingTokens(redisKey);
                long resetAfter = calculateResetTime(config, remaining);

                return RateLimitResult.allowed(
                        capacity,
                        remaining,
                        resetAfter,
                        RateLimitAlgorithm.TOKEN_BUCKET
                );
            } else {
                // Request denied
                long retryAfter = calculateRetryAfter(redisKey, config);
                return RateLimitResult.denied(
                        capacity,
                        retryAfter,
                        RateLimitAlgorithm.TOKEN_BUCKET
                );
            }
        } catch (Exception e) {
            log.error("Error executing token bucket rate limiter for key: {}", redisKey, e);
            // Fail open - allow request if Redis is down
            return RateLimitResult.allowed(
                    capacity,
                    capacity,
                    config.getWindowSeconds(),
                    RateLimitAlgorithm.TOKEN_BUCKET
            );
        }
    }

    @Override
    public void reset(String key) {
        String redisKey = buildRedisKey(key);
        try {
            redisTemplate.delete(redisKey);
            log.debug("Reset rate limit for key: {}", redisKey);
        } catch (Exception e) {
            log.error("Error resetting rate limit for key: {}", redisKey, e);
        }
    }

    private long getRemainingTokens(String redisKey) {
        try {
            String tokens = redisTemplate.opsForHash().get(redisKey, "tokens").toString();
            return (long) Math.floor(Double.parseDouble(tokens));
        } catch (Exception e) {
            log.warn("Error getting remaining tokens for key: {}", redisKey, e);
            return 0;
        }
    }

    private long calculateResetTime(RateLimitConfig config, long remaining) {
        // Calculate seconds until bucket is full again
        double refillRate = config.getEffectiveRefillRate();
        long tokensNeeded = config.getEffectiveBurstCapacity() - remaining;
        return (long) Math.ceil(tokensNeeded / refillRate);
    }

    private long calculateRetryAfter(String redisKey, RateLimitConfig config) {
        // Calculate seconds until at least one token is available
        double refillRate = config.getEffectiveRefillRate();
        return (long) Math.ceil(1.0 / refillRate);
    }

    private String buildRedisKey(String key) {
        return String.format("%s:token_bucket:%s",
                properties.getRedisKeyPrefix(),
                key);
    }
}
