package com.dbu.noncafe.security;

import static org.junit.jupiter.api.Assertions.*;

import com.dbu.noncafe.support.MutableClock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RateLimiterTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
    private final InMemoryRateLimiter limiter = new InMemoryRateLimiter(clock);

    @Test
    void blocksAfterLimit_thenAllowsInNextWindow_andKeysAreIndependent() {
        Duration minute = Duration.ofMinutes(1);
        assertTrue(limiter.tryAcquire("ip-1", 2, minute));
        assertTrue(limiter.tryAcquire("ip-1", 2, minute));
        assertFalse(limiter.tryAcquire("ip-1", 2, minute));
        assertTrue(limiter.tryAcquire("ip-2", 2, minute));

        clock.advance(Duration.ofSeconds(61));
        assertTrue(limiter.tryAcquire("ip-1", 2, minute));
    }
}
