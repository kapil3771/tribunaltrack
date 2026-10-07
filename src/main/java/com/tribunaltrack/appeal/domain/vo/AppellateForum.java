package com.tribunaltrack.appeal.domain.vo;

/**
 * Appellate forum for an appeal against a Tribunal award. Deliberately limited
 * to the constitutional courts plus an open OTHER; the project does not encode a
 * jurisdiction-specific forum list or a limitation period.
 */
public enum AppellateForum {
    HIGH_COURT,
    SUPREME_COURT,
    OTHER
}
