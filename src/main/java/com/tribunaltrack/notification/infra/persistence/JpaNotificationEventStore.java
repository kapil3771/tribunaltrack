package com.tribunaltrack.notification.infra.persistence;

import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import com.tribunaltrack.notification.domain.vo.NotificationStatus;
import com.tribunaltrack.notification.domain.vo.NotificationTopic;
import com.tribunaltrack.notification.domain.vo.NotificationType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

/**
 * Durable notification outbox store (NOTIF-001/002) over {@code notification_events}.
 */
@Repository
@Primary
public class JpaNotificationEventStore implements NotificationEventRepository {

    private final NotificationEventJpaRepository jpa;

    public JpaNotificationEventStore(NotificationEventJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public NotificationEvent save(NotificationEvent event) {
        NotificationEventJpaEntity entity = event.id() == null
                ? new NotificationEventJpaEntity() : jpa.findById(event.id()).orElseThrow();
        entity.type = event.type().name();
        entity.topic = event.topic().value();
        entity.caseId = event.caseId();
        entity.sourceEventId = event.sourceEventId();
        entity.occurredAt = event.occurredAt();
        entity.status = event.status().name();
        entity.attempts = event.attempts();
        entity.nextAttemptAt = event.nextAttemptAt();
        entity.deadLetteredAt = event.deadLetteredAt();
        entity.failureReason = event.lastError();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<NotificationEvent> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<NotificationEvent> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<NotificationEvent> findAll() {
        return jpa.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    public List<NotificationEvent> findDueForRetry(Instant now, int limit) {
        if (limit < 1) {
            return List.of();
        }
        return jpa.findDue(now, PageRequest.of(0, limit)).stream().map(this::toDomain).toList();
    }

    private NotificationEvent toDomain(NotificationEventJpaEntity entity) {
        return new NotificationEvent(entity.getId(), NotificationType.valueOf(entity.type),
                new NotificationTopic(entity.topic), entity.caseId, entity.sourceEventId,
                entity.occurredAt, NotificationStatus.valueOf(entity.status), entity.attempts,
                entity.nextAttemptAt, entity.failureReason, entity.deadLetteredAt);
    }
}
