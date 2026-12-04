package com.tribunaltrack.notification.app.port;

import com.tribunaltrack.notification.domain.model.NotificationEvent;

/**
 * Outbound delivery port (Blueprint §11). The only adapter implemented in
 * Sprint 9 is Spring's in-process simple STOMP broker. The Blueprint §15 item 9
 * external RabbitMQ relay remains production-hardening work and is not claimed
 * as implemented.
 */
public interface EventPublisher {

    void publish(NotificationEvent notification);
}
