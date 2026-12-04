package com.tribunaltrack.notification.infra.messaging;

import com.tribunaltrack.notification.app.port.EventPublisher;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Delivers notifications to the documented STOMP destinations (Blueprint §11)
 * through Spring's in-process simple broker. The external RabbitMQ relay required
 * by Blueprint §15 item 9 is production-hardening work and is not implemented or
 * claimed.
 */
@Component
public class StompNotificationPublisher implements EventPublisher {

    private final SimpMessagingTemplate messaging;

    public StompNotificationPublisher(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @Override
    public void publish(NotificationEvent notification) {
        messaging.convertAndSend(notification.topic().value(), NotificationMessage.from(notification));
    }
}
