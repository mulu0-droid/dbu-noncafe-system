package com.dbu.noncafe.security;

import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

/** Shared limiter: limits hold across several backend servers. If Redis fails it degrades to the local limiter (never open). */
public class RedisRateLimiter implements RateLimiter {
    private static final Logger log = LoggerFactory.getLogger(RedisRateLimiter.class);
    // Atomic: increment and set the expiry in one step, so a crash can never leave a key that never expires.
    private static final DefaultRedisScript<Long> SCRIPT = new DefaultRedisScript<>(
            "local c = redis.call('INCR', KEYS[1]) if c == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end return c",
            Long.class);

    private final StringRedisTemplate redis;
    private final RateLimiter fallback;

    public RedisRateLimiter(StringRedisTemplate redis, RateLimiter fallback) {
        this.redis = redis;
        this.fallback = fallback;
    }

    @Override
    public boolean tryAcquire(String key, int limit, Duration window) {
        try {
            Long count = redis.execute(SCRIPT, List.of("rl:" + key), String.valueOf(window.toMillis()));
            return count == null || count <= limit;
        } catch (RuntimeException e) {
            log.warn("Redis rate limiter unavailable, using the local limiter: {}", e.getClass().getSimpleName());
            return fallback.tryAcquire(key, limit, window);
        }
    }
}
