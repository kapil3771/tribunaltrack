package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.MacadFeature;

/**
 * One printed MACAD scheme feature (DD §100.1), preserving the printed feature
 * and its verbatim particulars/details.
 */
public record MacadFeatureResponse(Long id, String code, int itemNo, String schemeFeature,
        String particularsDetails) {

    public static MacadFeatureResponse from(MacadFeature feature) {
        return new MacadFeatureResponse(feature.id(), feature.code().value(), feature.itemNo(),
                feature.schemeFeature(), feature.particularsDetails());
    }
}
