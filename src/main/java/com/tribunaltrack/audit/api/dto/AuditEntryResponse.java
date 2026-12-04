package com.tribunaltrack.audit.api.dto;

import com.tribunaltrack.audit.domain.model.AuditLog;
import java.time.Instant;
import java.util.UUID;

/** One audit trail row, including its chain linkage for external verification. */
public record AuditEntryResponse(UUID id, Long userId, Instant timestamp, String tableName, String recordId,
        String action, String outcome, String beforeValueJson, String afterValueJson, String errorCode,
        String errorMessage, String previousHash, String hash) {

    public static AuditEntryResponse from(AuditLog log) {
        return new AuditEntryResponse(log.id(), log.userId(), log.timestamp(), log.subject().tableName(),
                log.subject().recordId(), log.action(), log.outcome().name(), log.beforeValueJson(),
                log.afterValueJson(), log.errorCode(), log.errorMessage(), log.previousHash(), log.hash());
    }
}
