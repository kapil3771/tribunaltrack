package com.tribunaltrack.notification.domain.vo;

/**
 * Delivery state of a durable notification outbox row (NOTIF-001/002).
 *
 * <ul>
 *   <li>{@code PENDING} — awaiting first delivery attempt.</li>
 *   <li>{@code DISPATCHED} — delivered to the transport.</li>
 *   <li>{@code FAILED} — a delivery attempt failed; a retry is scheduled when
 *       {@code nextAttemptAt} is set and attempts remain.</li>
 *   <li>{@code DEAD_LETTER} — retries exhausted; retained for operator triage
 *       and never retried automatically again.</li>
 * </ul>
 */
public enum NotificationStatus {
    PENDING,
    DISPATCHED,
    FAILED,
    DEAD_LETTER
}
