package com.tribunaltrack.procedural.domain.vo;

/**
 * Type of procedural notice (PROC-001). The vocabulary is deliberately generic:
 * the project does not encode a statutory notice form for every purpose, so a
 * caller selects the documented purpose and supplies the addressee and text.
 */
public enum NoticeType {
    /** Intimation of a scheduled hearing to a party. */
    HEARING_NOTICE,
    /** Communication of a deposit direction and compliance duty. */
    DEPOSIT_NOTICE,
    /** Communication of a pronounced award/order. */
    AWARD_NOTICE,
    /** General service of process. */
    SERVICE_OF_PROCESS,
    /** Any other procedural communication. */
    OTHER
}
