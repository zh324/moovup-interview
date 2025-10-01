package com.example.ratelimiter;

import java.util.Objects;

public final class Bucket {
    private final double level; // current fill level (units)
    private final double lastTimestamp; // used only for leak calculation, never decreases
    private final Double lastSeenRequestTimestamp; // audit: last time any request was seen
    private final Double lastRejectedTimestamp; // audit: last time a request was rejected (nullable)

    public Bucket(double level, double lastTimestamp, Double lastSeenRequestTimestamp, Double lastRejectedTimestamp) {
        if (level < -1e-12) throw new IllegalArgumentException("level must be >= 0");
        this.level = Math.max(0.0, level);
        this.lastTimestamp = lastTimestamp;
        this.lastSeenRequestTimestamp = lastSeenRequestTimestamp;
        this.lastRejectedTimestamp = lastRejectedTimestamp;
    }

    public double getLevel() { return level; }
    public double getLastTimestamp() { return lastTimestamp; }
    public Double getLastSeenRequestTimestamp() { return lastSeenRequestTimestamp; }
    public Double getLastRejectedTimestamp() { return lastRejectedTimestamp; }

    public Bucket copy() {
        return new Bucket(this.level, this.lastTimestamp, this.lastSeenRequestTimestamp, this.lastRejectedTimestamp);
    }

    @Override
    public String toString() {
        return String.format("Bucket(level=%.6f, lastTimestamp=%.6f, lastSeen=%s, lastRejected=%s)",
                level,
                lastTimestamp,
                lastSeenRequestTimestamp == null ? "null" : String.format("%.6f", lastSeenRequestTimestamp),
                lastRejectedTimestamp == null ? "null" : String.format("%.6f", lastRejectedTimestamp)
        );
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Bucket)) return false;
        Bucket bucket = (Bucket) o;
        return Double.compare(bucket.level, level) == 0 &&
                Double.compare(bucket.lastTimestamp, lastTimestamp) == 0 &&
                Objects.equals(lastSeenRequestTimestamp, bucket.lastSeenRequestTimestamp) &&
                Objects.equals(lastRejectedTimestamp, bucket.lastRejectedTimestamp);
    }

    @Override
    public int hashCode() {
        return Objects.hash(level, lastTimestamp, lastSeenRequestTimestamp, lastRejectedTimestamp);
    }
}
