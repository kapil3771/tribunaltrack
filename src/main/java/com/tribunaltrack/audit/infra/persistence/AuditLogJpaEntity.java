package com.tribunaltrack.audit.infra.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * JPA mapping for {@code audit_logs}. Deliberately does not extend
 * {@code BaseEntity}: the row is append-only, so the shared optimistic-lock
 * version and updated-at/by columns must not exist (Blueprint §9 WORM).
 */
@Entity
@Table(name = "audit_logs")
public class AuditLogJpaEntity {

    @Id
    @Column(name = "id", nullable = false)
    UUID id;

    @Column(name = "user_id")
    Long userId;

    @Column(name = "timestamp", nullable = false)
    Instant timestamp;

    @Column(name = "table_name", nullable = false, length = 120)
    String tableName;

    @Column(name = "record_id", nullable = false, length = 120)
    String recordId;

    @Column(name = "action", nullable = false, length = 120)
    String action;

    @Column(name = "outcome", nullable = false, length = 16)
    String outcome;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "before_value_json")
    String beforeValueJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "after_value_json")
    String afterValueJson;

    @Column(name = "error_code", length = 120)
    String errorCode;

    @Column(name = "error_message")
    String errorMessage;

    @Column(name = "previous_hash", length = 64)
    String previousHash;

    @Column(name = "hash", nullable = false, length = 64)
    String hash;
}
