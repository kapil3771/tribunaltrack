package com.tribunaltrack.procedural.domain.vo;

/**
 * Lifecycle of a notice: DRAFT → ISSUED → (SERVED | ACKNOWLEDGED | FAILED |
 * RETURNED_UNSERVED). ISSUED is the dispatch state; service is only recorded
 * with an explicit date and proof reference.
 */
public enum NoticeStatus {
    DRAFT,
    ISSUED,
    SERVED,
    ACKNOWLEDGED,
    FAILED,
    RETURNED_UNSERVED
}
