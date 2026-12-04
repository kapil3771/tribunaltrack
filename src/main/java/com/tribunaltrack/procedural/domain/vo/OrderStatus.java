package com.tribunaltrack.procedural.domain.vo;

/** Order lifecycle (PROC-004): DRAFT → PRONOUNCED → CERTIFIED_COPY_ISSUED. */
public enum OrderStatus {
    DRAFT,
    PRONOUNCED,
    CERTIFIED_COPY_ISSUED
}
