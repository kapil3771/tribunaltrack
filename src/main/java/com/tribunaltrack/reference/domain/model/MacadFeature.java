package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One printed MACAD scheme feature — the Blueprint §2 {@code MACADFeature}
 * catalogue (DD §100.1, the twelve Form XIX "Scheme Features /
 * Particulars-Details" rows).
 *
 * <p>Read-only master data: {@code schemeFeature} and
 * {@code particularsDetails} hold the authoritative printed text verbatim and
 * {@code itemNo} is the printed numbering.
 */
public record MacadFeature(Long id, CatalogueCode code, int itemNo, String schemeFeature,
        String particularsDetails, int sortOrder) {

    public MacadFeature {
        if (id == null) {
            throw new ValidationException("MACAD feature id is required");
        }
        if (code == null) {
            throw new ValidationException("MACAD feature code is required");
        }
        if (itemNo <= 0) {
            throw new ValidationException("MACAD feature item number must be positive");
        }
        if (schemeFeature == null || schemeFeature.isBlank()) {
            throw new ValidationException("MACAD scheme feature is required");
        }
        if (particularsDetails == null || particularsDetails.isBlank()) {
            throw new ValidationException("MACAD particulars/details are required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("MACAD feature sort order must not be negative");
        }
    }
}
