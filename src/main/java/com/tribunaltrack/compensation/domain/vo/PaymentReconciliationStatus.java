package com.tribunaltrack.compensation.domain.vo;

/**
 * Reconciliation state of a recorded payment (DISB-002). RECORDED until a
 * reconciliation run; then MATCHED, PARTIAL, OVERPAID, or UNMATCHED when the
 * payment cannot be tied to a released allocation for a claimant on the award.
 */
public enum PaymentReconciliationStatus {
    RECORDED,
    MATCHED,
    PARTIAL,
    OVERPAID,
    UNMATCHED
}
