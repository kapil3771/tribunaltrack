package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.InjuryNature;

/**
 * One injury-nature catalogue entry (DD §79 — Simple / Grievous). {@code name}
 * is the authoritative printed label; {@code code} is the technical identifier
 * only.
 */
public record InjuryNatureResponse(Long id, String code, String name) {

    public static InjuryNatureResponse from(InjuryNature injuryNature) {
        return new InjuryNatureResponse(injuryNature.id(), injuryNature.code().value(), injuryNature.name());
    }
}
