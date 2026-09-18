package com.tribunaltrack.notification.domain.vo;

/**
 * Delivery state of a transient notification record. There is no persisted
 * outbox and no retry/replay mechanism in Sprint 9 (no authoritative schema),
 * so {@code FAILED} is terminal and observable only within the running instance.
 */
public enum NotificationStatus {
    PENDING,
    DISPATCHED,
    FAILED
}
