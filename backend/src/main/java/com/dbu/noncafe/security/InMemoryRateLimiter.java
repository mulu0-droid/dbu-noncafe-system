package com.dbu.noncafe.security;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Fast fixed-window limiter for ONE server instance (also the fallback when Redis is unreachable). */
public class InMemoryRateLimiter implements RateLimiter {
    private record Window(long startMillis, long lengthMillis, int count) {}

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final AtomicInteger calls = new AtomicInteger();
    private final Clock clock;

    public InMemoryRateLimiter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean tryAcquire(String key, int limit, Duration window) {
        long now = clock.millis();
        long len = window.toMillis();
        if ((calls.incrementAndGet() & 1023) == 0) {
            evictExpired(now); // housekeeping every ~1000 calls, so memory cannot grow without bound
        }
        boolean[] allowed = new boolean[1];
        windows.compute(key, (k, cur) -> {
            if (cur == null || now - cur.startMillis() >= cur.lengthMillis()) {
                allowed[0] = true;
                return new Window(now, len, 1);
            }
            if (cur.count() < limit) {
                allowed[0] = true;
                return new Window(cur.startMillis(), cur.lengthMillis(), cur.count() + 1);
            }
            allowed[0] = false;
            return cur;
        });
        return allowed[0];
    }

    void evictExpired(long now) {
        windows.entrySet().removeIf(e -> now - e.getValue().startMillis() >= e.getValue().lengthMillis());
    }
}
