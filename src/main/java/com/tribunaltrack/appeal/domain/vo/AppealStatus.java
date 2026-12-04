package com.tribunaltrack.appeal.domain.vo;

/**
 * Appeal lifecycle (APL-001): FILED → ADMITTED → DISPOSED | REMANDED, or
 * WITHDRAWN. A stay is tracked independently of this status (granted/lifted),
 * so "stay active" is derived, never conflated with appeal status.
 */
public enum AppealStatus {
    FILED,
    ADMITTED,
    DISPOSED,
    REMANDED,
    WITHDRAWN
}
