package com.tribunaltrack.notification.app;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Delivery/retry configuration for the durable notification outbox (NOTIF-002).
 * Defaults are safe and product-chosen (no statutory retry policy exists); they
 * are environment-overridable. A zero {@code maxAttempts} is rejected so the
 * outbox can never be configured to silently drop every notification.
 */
@ConfigurationProperties("notification.delivery")
public record NotificationDeliveryProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("3") int maxAttempts,
        @DefaultValue("PT30S") Duration initialBackoff,
        @DefaultValue("2.0") double multiplier,
        @DefaultValue("PT30M") Duration maxBackoff,
        @DefaultValue("100") int batchSize) {

    public NotificationDeliveryProperties {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("notification.delivery.max-attempts must be at least 1");
        }
        if (initialBackoff == null || initialBackoff.isNegative() || initialBackoff.isZero()) {
            throw new IllegalArgumentException("notification.delivery.initial-backoff must be positive");
        }
        if (multiplier < 1.0) {
            throw new IllegalArgumentException("notification.delivery.multiplier must be at least 1.0");
        }
        if (maxBackoff == null || maxBackoff.compareTo(initialBackoff) < 0) {
            throw new IllegalArgumentException("notification.delivery.max-backoff must be >= initial-backoff");
        }
        if (batchSize < 1) {
            throw new IllegalArgumentException("notification.delivery.batch-size must be at least 1");
        }
    }
}
