package com.tribunaltrack.notification.api.dto;

import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import java.time.Instant;
import java.util.UUID;

/** Read model for a durable notification (NOTIF-003). */
public record NotificationResponse(
        Long id,
        NotificationType type,
        String topic,
        Long caseId,
        UUID sourceEventId,
        Instant occurredAt,
        NotificationStatus status) {

    public static NotificationResponse from(NotificationEvent event) {
        return new NotificationResponse(event.id(), event.type(), event.topic().value(),
                event.caseId(), event.sourceEventId(), event.occurredAt(), event.status());
    }
}
