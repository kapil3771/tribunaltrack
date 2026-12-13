package com.tribunaltrack.notification.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NotificationRetryPolicyTest {

    private static final Instant NOW = Instant.parse("2026-10-08T00:00:00Z");

    private NotificationRetryPolicy policy() {
        return new NotificationRetryPolicy(new NotificationDeliveryProperties(
                true, 4, Duration.ofSeconds(10), 2.0, Duration.ofSeconds(100), 50));
    }

    @Test
    void backoffGrowsExponentiallyAndIsCapped() {
        NotificationRetryPolicy policy = policy();
        assertEquals(NOW.plusSeconds(10), policy.nextAttemptAt(1, NOW));
        assertEquals(NOW.plusSeconds(20), policy.nextAttemptAt(2, NOW));
        assertEquals(NOW.plusSeconds(40), policy.nextAttemptAt(3, NOW));
        assertEquals(NOW.plusSeconds(80), policy.nextAttemptAt(4, NOW));
        assertEquals(NOW.plusSeconds(100), policy.nextAttemptAt(5, NOW));
    }

    @Test
    void exhaustedHonoursConfiguredBudget() {
        NotificationRetryPolicy policy = policy();
        assertFalse(policy.exhausted(3));
        assertTrue(policy.exhausted(4));
        assertTrue(policy.exhausted(9));
    }

    @Test
    void rejectsNonPositiveAttemptIndex() {
        assertThrows(IllegalArgumentException.class, () -> policy().nextAttemptAt(0, NOW));
    }

    @Test
    void propertiesRejectUnsafeConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new NotificationDeliveryProperties(
                true, 0, Duration.ofSeconds(1), 2.0, Duration.ofSeconds(2), 10));
        assertThrows(IllegalArgumentException.class, () -> new NotificationDeliveryProperties(
                true, 3, Duration.ofSeconds(10), 2.0, Duration.ofSeconds(1), 10));
    }
}
