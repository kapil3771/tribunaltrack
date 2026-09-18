package com.tribunaltrack.audit.api.dto;

import java.time.Instant;

/**
 * Read-side audit filter (Sprint 10 decision 6). All members are optional except
 * paging bounds, which the controller defaults and caps.
 */
public record AuditSearchRequest(Long userId, String tableName, String recordId, String action, String outcome,
        Instant from, Instant to, int page, int size) {
}
