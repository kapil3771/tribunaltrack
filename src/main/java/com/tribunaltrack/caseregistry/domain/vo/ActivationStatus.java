package com.tribunaltrack.caseregistry.domain.vo;

/** Lifecycle of a staff-issued stakeholder activation code. */
public enum ActivationStatus {
    PENDING,
    CONSUMED,
    EXPIRED,
    REVOKED
}
