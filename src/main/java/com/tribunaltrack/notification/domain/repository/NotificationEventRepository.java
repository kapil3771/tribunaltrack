package com.tribunaltrack.notification.domain.repository;

import com.tribunaltrack.notification.domain.model.NotificationEvent;
import java.util.Optional;

/**
 * Persistence port for the transient {@link NotificationEvent} aggregate. The
 * Sprint 9 adapter is in-memory; no durable store exists because the Blueprint
 * and Data Dictionary define no Notification schema.
 */
public interface NotificationEventRepository {

    NotificationEvent save(NotificationEvent event);

    Optional<NotificationEvent> findById(Long id);
}
