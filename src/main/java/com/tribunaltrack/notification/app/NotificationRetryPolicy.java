package com.tribunaltrack.notification.app;

import java.time.Duration;
import java.time.Instant;

/**
 * Exponential-backoff schedule for outbox retries (NOTIF-002), derived from
 * {@link NotificationDeliveryProperties}. Pure and deterministic so it is
 * unit-testable and so a retry decision never depends on wall-clock state.
 */
public class NotificationRetryPolicy {

    private final int maxAttempts;
    private final Duration initialBackoff;
    private final double multiplier;
    private final Duration maxBackoff;

    public NotificationRetryPolicy(NotificationDeliveryProperties properties) {
        this.maxAttempts = properties.maxAttempts();
        this.initialBackoff = properties.initialBackoff();
        this.multiplier = properties.multiplier();
        this.maxBackoff = properties.maxBackoff();
    }

    public int maxAttempts() {
        return maxAttempts;
    }

    /** True when {@code failedAttempts} have consumed the whole retry budget. */
    public boolean exhausted(int failedAttempts) {
        return failedAttempts >= maxAttempts;
    }

    /** Next attempt instant after {@code failedAttempts} failures, capped at max backoff. */
    public Instant nextAttemptAt(int failedAttempts, Instant now) {
        if (failedAttempts < 1) {
            throw new IllegalArgumentException("failedAttempts must be at least 1");
        }
        double factor = Math.pow(multiplier, failedAttempts - 1);
        long millis = Math.min(maxBackoff.toMillis(), Math.round(initialBackoff.toMillis() * factor));
        return now.plusMillis(Math.max(0, millis));
    }
}
