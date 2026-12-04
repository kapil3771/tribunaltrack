package com.tribunaltrack.notification.infra.messaging;

import com.tribunaltrack.notification.domain.model.NotificationEvent;
import java.time.Instant;
import java.util.UUID;

/**
 * STOMP wire envelope. It carries only values already present on the consumed
 * producer events (case id, event identity, occurrence timestamp) plus the
 * derived notification category: no template text, statutory recipient rule, or
 * invented payload field.
 */
public record NotificationMessage(String type, Long caseId, UUID eventId, Instant occurredAt) {

    public static NotificationMessage from(NotificationEvent notification) {
        return new NotificationMessage(notification.type().name(), notification.caseId(),
                notification.sourceEventId(), notification.occurredAt());
    }
}
