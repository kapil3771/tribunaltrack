package com.tribunaltrack.procedural.domain.vo;

/**
 * Reasoned-order types (PROC-004). The register holds every reasoned order the
 * Tribunal pronounces, distinct from the workflow's case-status transitions.
 */
public enum OrderType {
    PROCEDURAL,
    INTERIM,
    DIRECTIONS,
    AWARD,
    CLOSURE,
    REVIVAL,
    OTHER
}
