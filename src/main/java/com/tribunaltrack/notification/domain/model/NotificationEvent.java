package com.tribunaltrack.notification.domain.model;

import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.UUID;

/**
 * Notification outbox unit (Blueprint §2/§11, NOTIF-001/002).
 *
 * <p>Durable: persistence is {@code notification_events} (V24, extended by V26).
 * The row records the consumed producer event, its routing topic, the delivery
 * state, and — for reliability — the number of failed attempts, the next retry
 * instant (exponential backoff), the last error, and the dead-letter instant.
 *
 * <p>Delivery is at-least-once and the table is unique on
 * {@code (source_event_id, type)}, so a duplicate producer delivery cannot mint a
 * second row; consumers must still be idempotent on that identity.
 */
public record NotificationEvent(Long id, NotificationType type, NotificationTopic topic, Long caseId,
        UUID sourceEventId, Instant occurredAt, NotificationStatus status, int attempts,
        Instant nextAttemptAt, String lastError, Instant deadLetteredAt) {

    private static final int MAX_ERROR_LENGTH = 500;

    public NotificationEvent {
        if (type == null) {
            throw new ValidationException("Notification type is required");
        }
        if (topic == null) {
            throw new ValidationException("Notification topic is required");
        }
        if (caseId == null) {
            throw new ValidationException("Case id is required");
        }
        if (sourceEventId == null) {
            throw new ValidationException("Source event identity is required");
        }
        if (occurredAt == null) {
            throw new ValidationException("Occurrence timestamp is required");
        }
        if (status == null) {
            throw new ValidationException("Notification status is required");
        }
        if (attempts < 0) {
            throw new ValidationException("Notification attempt count cannot be negative");
        }
    }

    public static NotificationEvent pending(NotificationType type, NotificationTopic topic, Long caseId,
            UUID sourceEventId, Instant occurredAt) {
        return new NotificationEvent(null, type, topic, caseId, sourceEventId, occurredAt,
                NotificationStatus.PENDING, 0, occurredAt, null, null);
    }

    public NotificationEvent withId(Long assignedId) {
        return new NotificationEvent(assignedId, type, topic, caseId, sourceEventId, occurredAt, status,
                attempts, nextAttemptAt, lastError, deadLetteredAt);
    }

    public NotificationEvent markDispatched() {
        return new NotificationEvent(id, type, topic, caseId, sourceEventId, occurredAt,
                NotificationStatus.DISPATCHED, attempts, null, lastError, null);
    }

    /** Terminal failure with no retry scheduled (kept for callers that give up explicitly). */
    public NotificationEvent markFailed() {
        return new NotificationEvent(id, type, topic, caseId, sourceEventId, occurredAt,
                NotificationStatus.FAILED, attempts, nextAttemptAt, lastError, null);
    }

    /** Records a failed attempt and schedules the next one after backoff. */
    public NotificationEvent scheduledRetry(String error, Instant nextAttemptAt) {
        if (nextAttemptAt == null) {
            throw new ValidationException("Next retry instant is required");
        }
        return new NotificationEvent(id, type, topic, caseId, sourceEventId, occurredAt,
                NotificationStatus.FAILED, attempts + 1, nextAttemptAt, normalise(error), null);
    }

    /** Records a failed attempt with no further retries; the row is retained. */
    public NotificationEvent markDeadLetter(String error, Instant deadLetteredAt) {
        if (deadLetteredAt == null) {
            throw new ValidationException("Dead-letter instant is required");
        }
        return new NotificationEvent(id, type, topic, caseId, sourceEventId, occurredAt,
                NotificationStatus.DEAD_LETTER, attempts + 1, null, normalise(error), deadLetteredAt);
    }

    /** A row is retryable once an attempt has failed (PENDING rows are the dispatcher's first attempt). */
    public boolean isRetryable() {
        return status == NotificationStatus.FAILED;
    }

    public boolean isDueAt(Instant now) {
        return isRetryable() && nextAttemptAt != null && !nextAttemptAt.isAfter(now);
    }

    private static String normalise(String error) {
        if (error == null) {
            return null;
        }
        return error.length() <= MAX_ERROR_LENGTH ? error : error.substring(0, MAX_ERROR_LENGTH);
    }
}
