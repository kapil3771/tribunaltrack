package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One statutory injury nature — the Blueprint §2 {@code InjuryNature} catalogue.
 *
 * <p>The Blueprint names this catalogue without citing a DD section and the DD
 * holds two candidate vocabularies. This catalogue is DD §79
 * ({@code DARFinding.InjuryNature}: Simple / Grievous), the Form VII/DAR
 * classification used for offence-charging; the DD §51.iii clinical categories
 * remain a medical taxonomy outside Reference master data.
 */
public record InjuryNature(Long id, CatalogueCode code, String name, int sortOrder) {

    public InjuryNature {
        if (id == null) {
            throw new ValidationException("Injury nature id is required");
        }
        if (code == null) {
            throw new ValidationException("Injury nature code is required");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Injury nature name is required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("Injury nature sort order must not be negative");
        }
    }
}
