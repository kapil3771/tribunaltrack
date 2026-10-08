package com.tribunaltrack.notification.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notification_events")
public class NotificationEventJpaEntity extends BaseEntity {

    @Column(nullable = false, length = 40)
    String type;

    @Column(nullable = false, length = 200)
    String topic;

    @Column(name = "case_id", nullable = false)
    Long caseId;

    @Column(name = "source_event_id", nullable = false)
    UUID sourceEventId;

    @Column(name = "occurred_at", nullable = false)
    Instant occurredAt;

    @Column(nullable = false, length = 20)
    String status;

    @Column(nullable = false)
    int attempts;

    @Column(name = "failure_reason", length = 500)
    String failureReason;

    @Column(name = "next_attempt_at")
    Instant nextAttemptAt;

    @Column(name = "dead_lettered_at")
    Instant deadLetteredAt;

    @Column(name = "claimed_by", length = 100)
    String claimedBy;

    @Column(name = "claimed_at")
    Instant claimedAt;
}
