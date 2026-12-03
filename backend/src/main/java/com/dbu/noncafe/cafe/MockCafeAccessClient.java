package com.dbu.noncafe.cafe;

import com.dbu.noncafe.common.CafeUnavailableException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** DEMO ONLY (app.cafe.mode=mock). Behaves like an idempotent Cafe system and can be switched into an outage. */
@Component
@ConditionalOnProperty(name = "app.cafe.mode", havingValue = "mock")
public class MockCafeAccessClient implements CafeAccessClient {
    private final Map<String, String> blocks = new ConcurrentHashMap<>(); // idempotencyKey -> external reference
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicBoolean failing = new AtomicBoolean(false);

    @Override
    public CafeResult blockAccess(String studentId, String idempotencyKey) {
        calls.incrementAndGet();
        if (failing.get()) {
            throw new CafeUnavailableException("Mock Cafe system is in a simulated outage");
        }
        String ref = blocks.computeIfAbsent(idempotencyKey, k -> "MOCK-" + UUID.randomUUID()); // same key -> same grant
        return new CafeResult(true, ref);
    }

    public void setFailing(boolean on) { failing.set(on); }

    public boolean isFailing() { return failing.get(); }

    public int totalCalls() { return calls.get(); }

    public int distinctBlocks() { return blocks.size(); }
}
