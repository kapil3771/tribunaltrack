package com.tribunaltrack.shared.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Base type for in-process domain events published via Spring's
 * {@code ApplicationEventPublisher} for cross-context reactions — deadline
 * generation, notifications, audit (Blueprint §1, §14).
 *
 * <p>Framework-free: carries an identity and occurrence timestamp only. Each
 * event captures its {@code occurredAt} at construction.
 */
public abstract class DomainEvent {

    private final UUID eventId;
    private final Instant occurredAt;

    protected DomainEvent() {
        this.eventId = UUID.randomUUID();
        this.occurredAt = Instant.now();
    }

    /** Unique identity of this event instance. */
    public UUID eventId() {
        return eventId;
    }

    /** When the event occurred. */
    public Instant occurredAt() {
        return occurredAt;
    }
}
