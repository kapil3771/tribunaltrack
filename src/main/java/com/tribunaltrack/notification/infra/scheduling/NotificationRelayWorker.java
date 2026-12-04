package com.tribunaltrack.notification.infra.scheduling;

import com.tribunaltrack.notification.app.NotificationDeliveryProperties;
import com.tribunaltrack.notification.app.NotificationDispatchService;
import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import java.time.Instant;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Durable outbox relay (NOTIF-002). On a fixed schedule it reads due retries and
 * re-attempts delivery with the shared exponential-backoff policy.
 *
 * <p>Multi-instance safety comes from the existing ShedLock JDBC lock: only one
 * node runs a given tick, so two instances cannot re-deliver the same row
 * concurrently. Delivery remains at-least-once; duplicate suppression is the
 * outbox's {@code (source_event_id, type)} unique constraint plus consumer
 * idempotency.
 */
@Component
@ConditionalOnProperty(name = "notification.delivery.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationRelayWorker {

    private static final Logger log = LoggerFactory.getLogger(NotificationRelayWorker.class);

    private final NotificationEventRepository notifications;
    private final NotificationDispatchService dispatch;
    private final NotificationDeliveryProperties properties;

    public NotificationRelayWorker(NotificationEventRepository notifications, NotificationDispatchService dispatch,
            NotificationDeliveryProperties properties) {
        this.notifications = notifications;
        this.dispatch = dispatch;
        this.properties = properties;
    }

    @Scheduled(cron = "${notification.delivery.relay-cron:*/30 * * * * *}")
    @SchedulerLock(name = "notificationRelay", lockAtLeastFor = "PT10S", lockAtMostFor = "PT5M")
    public void relayDueNotifications() {
        Instant now = Instant.now();
        List<NotificationEvent> due = notifications.findDueForRetry(now, properties.batchSize());
        if (due.isEmpty()) {
            return;
        }
        log.debug("Notification relay draining {} due outbox rows", due.size());
        due.forEach(dispatch::attempt);
    }
}
