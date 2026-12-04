package com.tribunaltrack.audit.domain.vo;

import com.tribunaltrack.shared.exception.ValidationException;

/**
 * The audited record reference: the Blueprint §4 {@code (table_name, record_id)}
 * pair, which is also one of the required indexes.
 *
 * <p>{@code recordId} is deliberately a string: the approved Sprint 10 decision
 * requires VARCHAR so non-UUID identifiers (for example a milestone name or an
 * attempted username) can be audited without assuming a UUID.
 */
public record AuditSubject(String tableName, String recordId) {

    private static final int MAX_LENGTH = 120;

    public AuditSubject {
        tableName = require(tableName, "Audit table name");
        recordId = require(recordId, "Audit record id");
    }

    private static String require(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(label + " is required");
        }
        if (value.length() > MAX_LENGTH) {
            throw new ValidationException(label + " must not exceed " + MAX_LENGTH + " characters");
        }
        return value.trim();
    }
}
