package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.DirectionCatalogue;

/**
 * One printed Tribunal direction (DD §81.1.1), preserving both the defaulting
 * party and the verbatim document/direction sought.
 */
public record DirectionCatalogueResponse(Long id, String code, String itemLabel, String defaultingParty,
        String documentSought) {

    public static DirectionCatalogueResponse from(DirectionCatalogue direction) {
        return new DirectionCatalogueResponse(direction.id(), direction.code().value(), direction.itemLabel(),
                direction.defaultingParty(), direction.documentSought());
    }
}
