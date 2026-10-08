package com.tribunaltrack.retention.api.dto;

import com.tribunaltrack.retention.domain.LegalHold;
import java.time.Instant;

public record LegalHoldResponse(Long id, String subjectType, String subjectId, String reason, Long placedBy,
        Instant placedAt, Long releasedBy, Instant releasedAt, String releaseReason, boolean active) {

    public static LegalHoldResponse from(LegalHold hold) {
        return new LegalHoldResponse(hold.id(), hold.subjectType(), hold.subjectId(), hold.reason(), hold.placedBy(),
                hold.placedAt(), hold.releasedBy(), hold.releasedAt(), hold.releaseReason(), hold.isActive());
    }
}
