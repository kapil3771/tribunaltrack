package com.tribunaltrack.retention.domain;

import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;

/**
 * A legal hold suspends retention for one subject. While active it must block any
 * archival or anonymisation of that subject (SEC-004). Holds are released
 * explicitly with a reason; they are never auto-expired, because no authoritative
 * hold duration exists.
 */
public record LegalHold(Long id, String subjectType, String subjectId, String reason, Long placedBy,
        Instant placedAt, Long releasedBy, Instant releasedAt, String releaseReason) {

    public LegalHold {
        subjectType = require(subjectType, "Legal-hold subject type");
        subjectId = require(subjectId, "Legal-hold subject id");
        reason = require(reason, "Legal-hold reason");
        if (placedAt == null) {
            throw new ValidationException("Legal-hold placement instant is required");
        }
        if (releasedAt != null && (releaseReason == null || releaseReason.isBlank())) {
            throw new ValidationException("Legal-hold release reason is required");
        }
    }

    public static LegalHold place(String subjectType, String subjectId, String reason, Long placedBy, Instant placedAt) {
        return new LegalHold(null, subjectType, subjectId, reason, placedBy, placedAt, null, null, null);
    }

    public LegalHold withId(Long assignedId) {
        return new LegalHold(assignedId, subjectType, subjectId, reason, placedBy, placedAt, releasedBy, releasedAt,
                releaseReason);
    }

    public LegalHold release(Long actor, String releaseReason, Instant releasedAt) {
        if (isReleased()) {
            throw new ValidationException("Legal hold is already released");
        }
        return new LegalHold(id, subjectType, subjectId, reason, placedBy, placedAt, actor, releasedAt, releaseReason);
    }

    public boolean isActive() {
        return releasedAt == null;
    }

    public boolean isReleased() {
        return releasedAt != null;
    }

    private static String require(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        return value.trim();
    }
}
