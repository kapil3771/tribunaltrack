package com.tribunaltrack.notification.app;

import com.tribunaltrack.notification.app.port.EventPublisher;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Fan-out application service (Blueprint §6: {@code NotificationDispatchService}
 * to STOMP push). It records the transient notification, routes it, and delivers
 * it through {@link EventPublisher}.
 *
 * <p>Delivery is best-effort: a publisher failure marks the record {@code FAILED}
 * and is logged rather than propagated, because the listener runs after the
 * producer transaction committed and must not surface a failure into producer
 * state. No outbox, retry, or replay exists; persistence is explicitly out of
 * scope for Sprint 9.
 */
@Service
public class NotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchService.class);

    private final NotificationEventRepository notifications;
    private final NotificationRouting routing;
    private final EventPublisher publisher;

    public NotificationDispatchService(NotificationEventRepository notifications, NotificationRouting routing,
            EventPublisher publisher) {
        this.notifications = notifications;
        this.routing = routing;
        this.publisher = publisher;
    }

    public NotificationEvent dispatch(NotificationType type, Long caseId, UUID sourceEventId, Instant occurredAt) {
        NotificationEvent pending = notifications.save(
                NotificationEvent.pending(type, routing.route(type, caseId), caseId, sourceEventId, occurredAt));
        try {
            publisher.publish(pending);
        } catch (RuntimeException failure) {
            log.warn("Notification dispatch failed: type={} caseId={} eventId={}", type, caseId, sourceEventId,
                    failure);
            return notifications.save(pending.markFailed());
        }
        return notifications.save(pending.markDispatched());
    }
}
