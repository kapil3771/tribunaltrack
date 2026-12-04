package com.tribunaltrack.postaward.domain.vo;

/**
 * Lifecycle of a single post-award obligation. {@code OPEN → SUBMITTED →
 * COMPLETED} (submission is optional for duties completed directly), or
 * {@code OPEN/SUBMITTED → CANCELLED} for a documented exception. COMPLETED and
 * CANCELLED are terminal.
 */
public enum ObligationStatus {
    OPEN,
    SUBMITTED,
    COMPLETED,
    CANCELLED
}
