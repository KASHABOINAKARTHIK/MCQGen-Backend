package com.mcqgen.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory token bucket. Fine for a single instance; for several instances back it with Redis
 * (e.g. Bucket4j) behind the same interface.
 */
@Component
public class RateLimiter {
    private static final class Bucket {
        double tokens;
        long lastNanos;
        long windowNanos;
    }

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    /** @return 0 when allowed, otherwise the number of seconds until the next request would be allowed. */
    public long tryConsume(String key, int capacity, Duration window) {
        long now = System.nanoTime();
        Bucket b = buckets.computeIfAbsent(key, k -> {
            Bucket nb = new Bucket();
            nb.tokens = capacity;
            nb.lastNanos = now;
            nb.windowNanos = window.toNanos();
            return nb;
        });
        synchronized (b) {
            double perNano = (double) capacity / window.toNanos();
            b.tokens = Math.min(capacity, b.tokens + (now - b.lastNanos) * perNano);
            b.lastNanos = now;
            if (b.tokens >= 1) {
                b.tokens -= 1;
                return 0;
            }
            return (long) Math.ceil((1 - b.tokens) / perNano / 1_000_000_000d);
        }
    }

    /** Drop buckets that have been idle longer than their window (they would be full again anyway). */
    @Scheduled(fixedDelay = 600_000)
    void evictIdle() {
        long now = System.nanoTime();
        buckets.entrySet().removeIf(e -> now - e.getValue().lastNanos > e.getValue().windowNanos);
    }
}
