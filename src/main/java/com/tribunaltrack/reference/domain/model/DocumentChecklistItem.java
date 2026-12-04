package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One printed checklist entry — the Blueprint §2 {@code DocumentChecklistItem}
 * catalogue (DD §81.2.1, the DAR attachment catalogue on Form VII).
 *
 * <p>Both printed pieces of information are preserved: {@code grouping}
 * (General / DEATH CASE / INJURY CASE / OTHER DOCUMENTS, as printed) and
 * {@code documentName} (verbatim).
 *
 * <p>Read-only master data: the domain API exposes no mutator.
 */
public record DocumentChecklistItem(Long id, CatalogueCode code, String itemLabel, String grouping,
        String documentName, int sortOrder) {

    public DocumentChecklistItem {
        if (id == null) {
            throw new ValidationException("Document checklist item id is required");
        }
        if (code == null) {
            throw new ValidationException("Document checklist item code is required");
        }
        if (itemLabel == null || itemLabel.isBlank()) {
            throw new ValidationException("Document checklist item label is required");
        }
        if (grouping == null || grouping.isBlank()) {
            throw new ValidationException("Document checklist grouping is required");
        }
        if (documentName == null || documentName.isBlank()) {
            throw new ValidationException("Document checklist document name is required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("Document checklist sort order must not be negative");
        }
    }
}
