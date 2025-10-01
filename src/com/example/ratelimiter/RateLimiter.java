package com.example.ratelimiter;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class RateLimiter {
    public final double capacity;
    public final double leakRate; // units per second
    // immutable mapping: for "functional" style we copy map on updates
    private final Map<String, Bucket> buckets;

    public RateLimiter(double capacity, double leakRate) {
        this(capacity, leakRate, Collections.emptyMap());
    }

    private RateLimiter(double capacity, double leakRate, Map<String, Bucket> buckets) {
        if (capacity < 0) throw new IllegalArgumentException("capacity must be >= 0");
        if (leakRate < 0) throw new IllegalArgumentException("leakRate must be >= 0");
        this.capacity = capacity;
        this.leakRate = leakRate;
        this.buckets = Collections.unmodifiableMap(buckets);
    }

    // Create factory
    public static RateLimiter create(double capacity, double leakRate) {
        return new RateLimiter(capacity, leakRate);
    }

    // Return pair [allowed, newLimiter]
    public Result allowRequest(String userId, double timestamp) {
        Objects.requireNonNull(userId, "userId");
        Bucket old = buckets.get(userId);
        if (old == null) {
            // New user: treat old.level = 0 and old.lastTimestamp = timestamp (no negative leak)
            double elapsed = 0.0;
            double leaked = elapsed * leakRate;
            double levelAfterLeak = Math.max(0.0, 0.0 - leaked);
            double levelAfterAdd = levelAfterLeak + 1.0;
            if (levelAfterAdd > capacity + 1e-12) {
                // Even empty bucket cannot accept one unit: create bucket for audit but do not change leak base
                Bucket newBucket = new Bucket(
                        0.0,           // level unchanged
                        timestamp,     // lastTimestamp set to timestamp (since no prior info)
                        timestamp,     // lastSeenRequestTimestamp
                        timestamp      // lastRejectedTimestamp because it's rejected
                );
                Map<String, Bucket> newMap = copyAndPut(userId, newBucket);
                return new Result(false, new RateLimiter(capacity, leakRate, newMap));
            } else {
                // allowed: lastTimestamp should be timestamp (no prior timestamp to compare)
                Bucket newBucket = new Bucket(
                        levelAfterAdd,
                        timestamp,
                        timestamp,
                        null
                );
                Map<String, Bucket> newMap = copyAndPut(userId, newBucket);
                return new Result(true, new RateLimiter(capacity, leakRate, newMap));
            }
        } else {
            // compute leaked using lastTimestamp (never negative)
            double elapsed = timestamp - old.getLastTimestamp();
            if (elapsed < 0) elapsed = 0.0;
            double leaked = elapsed * leakRate;
            double levelAfterLeak = Math.max(0.0, old.getLevel() - leaked);
            double levelAfterAdd = levelAfterLeak + 1.0;

            // Decide whether to allow
            if (levelAfterAdd > capacity + 1e-12) {
                // reject: do not change lastTimestamp used for leak calculation (keep it non-decreasing)
                // but update audit fields: lastSeenRequestTimestamp and lastRejectedTimestamp
                Bucket updated = new Bucket(
                        old.getLevel(),                       // level unchanged
                        old.getLastTimestamp(),               // keep leak base unchanged
                        timestamp,                             // record we saw a request now
                        timestamp                              // record the rejection time
                );
                Map<String, Bucket> newMap = copyAndPut(userId, updated);
                return new Result(false, new RateLimiter(capacity, leakRate, newMap));
            } else {
                // allow: update level and advance lastTimestamp for leak calculation to max(old.lastTimestamp, timestamp)
                double newLastTs = Math.max(old.getLastTimestamp(), timestamp);
                Bucket updated = new Bucket(
                        levelAfterAdd,
                        newLastTs,
                        timestamp,
                        null
                );
                Map<String, Bucket> newMap = copyAndPut(userId, updated);
                return new Result(true, new RateLimiter(capacity, leakRate, newMap));
            }
        }
    }

    public Bucket getBucketState(String userId) {
        Bucket b = buckets.get(userId);
        return b == null ? null : b.copy();
    }

    private Map<String, Bucket> copyAndPut(String userId, Bucket b) {
        Map<String, Bucket> m = new HashMap<>(this.buckets);
        m.put(userId, b);
        return m;
    }

    public record Result(boolean allowed, RateLimiter limiter) {
    }
}
