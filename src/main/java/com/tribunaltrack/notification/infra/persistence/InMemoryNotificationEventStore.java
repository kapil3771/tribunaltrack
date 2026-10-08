package com.tribunaltrack.notification.infra.persistence;

import com.tribunaltrack.notification.domain.model.NotificationEvent;
import com.tribunaltrack.notification.domain.repository.NotificationEventRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * Development adapter for {@link NotificationEventRepository}: transient,
 * non-durable, and single-instance by decision, matching the Sprint 8
 * in-memory object-store and malware-scanner precedents.
 *
 * <p>No notification table or Flyway DDL is created. The Blueprint labels
 * NotificationEvent "transient/outbox" and defines no schema, and
 * DATA_DICTIONARY.md has no Notification section, so inventing persistence was
 * not permitted. Durable, multi-instance notification storage is deferred to
 * production hardening.
 */
@Component
public class InMemoryNotificationEventStore implements NotificationEventRepository {

    private final AtomicLong sequence = new AtomicLong();
    private final Map<Long, NotificationEvent> events = new ConcurrentHashMap<>();

    @Override
    public NotificationEvent save(NotificationEvent event) {
        NotificationEvent stored = event.id() == null ? event.withId(sequence.incrementAndGet()) : event;
        events.put(stored.id(), stored);
        return stored;
    }

    @Override
    public Optional<NotificationEvent> findById(Long id) {
        return Optional.ofNullable(events.get(id));
    }

    @Override
    public List<NotificationEvent> findByCaseId(Long caseId) {
        return events.values().stream()
                .filter(event -> event.caseId().equals(caseId))
                .sorted((a, b) -> Long.compare(a.id(), b.id()))
                .toList();
    }

    @Override
    public List<NotificationEvent> findAll() {
        return events.values().stream().sorted((a, b) -> Long.compare(a.id(), b.id())).toList();
    }

    @Override
    public List<NotificationEvent> findDueForRetry(Instant now, int limit) {
        if (limit < 1) {
            return List.of();
        }
        return events.values().stream()
                .filter(event -> event.isDueAt(now))
                .sorted(Comparator.comparing(NotificationEvent::nextAttemptAt))
                .limit(limit)
                .toList();
    }
}
