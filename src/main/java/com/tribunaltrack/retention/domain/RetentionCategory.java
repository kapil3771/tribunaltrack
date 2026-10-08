package com.tribunaltrack.retention.domain;

/**
 * Categories of repository data that a retention policy may cover. Categories
 * are descriptive only: whether any category is actually archived or anonymised
 * is decided by an approved, configured policy (SEC-004). No period is
 * hard-coded, because no authoritative retention period for MACT records has
 * been established.
 */
public enum RetentionCategory {
    CASE_RECORD,
    DOCUMENT,
    AUDIT_LOG,
    NOTIFICATION,
    FINANCIAL
}
