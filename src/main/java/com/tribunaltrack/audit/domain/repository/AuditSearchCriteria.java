package com.tribunaltrack.audit.domain.repository;

import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import java.time.Instant;

/**
 * Read-side filter for the audit trail (Sprint 10 decision 6): userId, table
 * name, record id, action, outcome, and timestamp range. Every member is
 * optional; {@code null} means "no filter".
 */
public record AuditSearchCriteria(Long userId, String tableName, String recordId, String action, AuditOutcome outcome,
        Instant from, Instant to) {

    public static AuditSearchCriteria unfiltered() {
        return new AuditSearchCriteria(null, null, null, null, null, null, null);
    }
}
