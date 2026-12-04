package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One printed direction — the Blueprint §2 {@code DirectionCatalogue} (DD
 * §81.1.1, the directions a Claims Tribunal may be requested to issue on Form
 * VII).
 *
 * <p>Both printed pieces of information are preserved: {@code defaultingParty}
 * (the party or authority directed) and {@code documentSought} (the verbatim
 * direction text, including its printed ellipsis). The DD §81.1 short party list
 * is not independently paired to rows and is deliberately not modelled here.
 *
 * <p>Read-only master data: the domain API exposes no mutator.
 */
public record DirectionCatalogue(Long id, CatalogueCode code, String itemLabel, String defaultingParty,
        String documentSought, int sortOrder) {

    public DirectionCatalogue {
        if (id == null) {
            throw new ValidationException("Direction catalogue id is required");
        }
        if (code == null) {
            throw new ValidationException("Direction catalogue code is required");
        }
        if (itemLabel == null || itemLabel.isBlank()) {
            throw new ValidationException("Direction catalogue item label is required");
        }
        if (defaultingParty == null || defaultingParty.isBlank()) {
            throw new ValidationException("Direction catalogue defaulting party is required");
        }
        if (documentSought == null || documentSought.isBlank()) {
            throw new ValidationException("Direction catalogue document sought is required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("Direction catalogue sort order must not be negative");
        }
    }
}
