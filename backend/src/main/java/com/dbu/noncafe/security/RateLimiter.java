package com.dbu.noncafe.security;

import java.time.Duration;

/** Counts events per key in a time window. In-memory by default; Redis when app.redis.enabled=true. */
public interface RateLimiter {
    /** @return true if this event is allowed, false if the limit for the window is already used up */
    boolean tryAcquire(String key, int limit, Duration window);
}
