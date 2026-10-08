package com.tribunaltrack.notification.domain.repository;

import com.tribunaltrack.notification.domain.model.NotificationEvent;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Persistence port for the durable {@link NotificationEvent} outbox
 * (NOTIF-001/002), backed by {@code notification_events}.
 */
public interface NotificationEventRepository {

    NotificationEvent save(NotificationEvent event);

    Optional<NotificationEvent> findById(Long id);

    List<NotificationEvent> findByCaseId(Long caseId);

    List<NotificationEvent> findAll();

    /**
     * Outbox rows eligible for retry at {@code now} (FAILED with a due
     * {@code nextAttemptAt}), oldest first, bounded to {@code limit}. Claiming is
     * coordinated by the relay's scheduler lock rather than by this read.
     */
    List<NotificationEvent> findDueForRetry(Instant now, int limit);
}
