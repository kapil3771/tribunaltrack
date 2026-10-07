package com.tribunaltrack.procedural.domain.vo;

/** Hearing lifecycle (PROC-002). ADJOURNED requires a stated reason. */
public enum HearingStatus {
    SCHEDULED,
    HELD,
    ADJOURNED,
    CANCELLED
}
