package com.tribunaltrack.retention.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "retention_legal_holds")
public class LegalHoldJpaEntity extends BaseEntity {

    @Column(name = "subject_type", nullable = false, length = 60)
    String subjectType;

    @Column(name = "subject_id", nullable = false, length = 120)
    String subjectId;

    @Column(nullable = false, length = 500)
    String reason;

    @Column(name = "placed_by")
    Long placedBy;

    @Column(name = "placed_at", nullable = false)
    Instant placedAt;

    @Column(name = "released_by")
    Long releasedBy;

    @Column(name = "released_at")
    Instant releasedAt;

    @Column(name = "release_reason", length = 500)
    String releaseReason;
}
