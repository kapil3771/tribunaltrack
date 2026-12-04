package com.tribunaltrack.notification.app;

import com.tribunaltrack.notification.app.port.EventPublisher;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import com.tribunaltrack.shared.observability.BusinessMetrics;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Fan-out application service (Blueprint §6: {@code NotificationDispatchService}
 * to STOMP push). It records the notification durably, routes it, and attempts an
 * immediate delivery through {@link EventPublisher}.
 *
 * <p>Delivery never surfaces a producer failure: the listener runs after the
 * producer transaction committed, so a publisher error is recorded on the outbox
 * row (with a backoff-scheduled retry) rather than propagated. The
 * {@link NotificationRelayWorker} drains due retries; after the configured
 * attempt budget the row is dead-lettered for operator triage.
 */
@Service
public class NotificationDispatchService {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatchService.class);

    private final NotificationEventRepository notifications;
    private final NotificationRouting routing;
    private final EventPublisher publisher;
    private final NotificationRetryPolicy retryPolicy;

    public NotificationDispatchService(NotificationEventRepository notifications, NotificationRouting routing,
            EventPublisher publisher, NotificationRetryPolicy retryPolicy) {
        this.notifications = notifications;
        this.routing = routing;
        this.publisher = publisher;
        this.retryPolicy = retryPolicy;
    }

    public NotificationEvent dispatch(NotificationType type, Long caseId, UUID sourceEventId, Instant occurredAt) {
        NotificationEvent pending = notifications.save(
                NotificationEvent.pending(type, routing.route(type, caseId), caseId, sourceEventId, occurredAt));
        return attempt(pending);
    }

    /** Single delivery attempt with failure recording. Shared with the relay worker. */
    public NotificationEvent attempt(NotificationEvent event) {
        try {
            publisher.publish(event);
            BusinessMetrics.notificationDispatched();
            return notifications.save(event.markDispatched());
        } catch (RuntimeException failure) {
            String reason = failure.getClass().getSimpleName() + ": " + failure.getMessage();
            int failedAttempts = event.attempts() + 1;
            log.warn("Notification delivery failed: type={} caseId={} eventId={} attempt={}",
                    event.type(), event.caseId(), event.sourceEventId(), failedAttempts, failure);
            if (retryPolicy.exhausted(failedAttempts)) {
                BusinessMetrics.notificationDeadLettered();
                return notifications.save(event.markDeadLetter(reason, Instant.now()));
            }
            BusinessMetrics.notificationRetryScheduled();
            return notifications.save(
                    event.scheduledRetry(reason, retryPolicy.nextAttemptAt(failedAttempts, Instant.now())));
        }
    }
}
