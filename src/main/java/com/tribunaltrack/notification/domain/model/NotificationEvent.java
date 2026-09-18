package com.tribunaltrack.notification.domain.model;

import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.UUID;

/**
 * Notification fan-out unit (Blueprint §2/§11), the aggregate this context owns.
 *
 * <p>Transient by design: the Blueprint labels it "transient/outbox", the §4
 * database blueprint defines no notification table, and DATA_DICTIONARY.md has
 * no Notification section. Sprint 9 therefore keeps it in memory behind
 * {@code NotificationEventRepository} rather than inventing a schema. The record
 * is non-durable and single-instance; production persistence is deferred to
 * hardening.
 *
 * <p>Fields are limited to what the consumed producer events already carry:
 * case id, source event identity, occurrence timestamp, plus the derived
 * category, destination, and delivery state.
 */
public record NotificationEvent(Long id, NotificationType type, NotificationTopic topic, Long caseId,
        UUID sourceEventId, Instant occurredAt, NotificationStatus status) {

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
    }

    public static NotificationEvent pending(NotificationType type, NotificationTopic topic, Long caseId,
            UUID sourceEventId, Instant occurredAt) {
        return new NotificationEvent(null, type, topic, caseId, sourceEventId, occurredAt, NotificationStatus.PENDING);
    }

    public NotificationEvent withId(Long assignedId) {
        return new NotificationEvent(assignedId, type, topic, caseId, sourceEventId, occurredAt, status);
    }

    public NotificationEvent markDispatched() {
        return new NotificationEvent(id, type, topic, caseId, sourceEventId, occurredAt, NotificationStatus.DISPATCHED);
    }

    public NotificationEvent markFailed() {
        return new NotificationEvent(id, type, topic, caseId, sourceEventId, occurredAt, NotificationStatus.FAILED);
    }
}
