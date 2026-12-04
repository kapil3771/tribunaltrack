package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.DocumentChecklistItem;

/**
 * One printed DAR attachment checklist entry (DD §81.2.1), preserving both the
 * printed grouping and the verbatim document name.
 */
public record DocumentChecklistItemResponse(Long id, String code, String itemLabel, String grouping,
        String documentName) {

    public static DocumentChecklistItemResponse from(DocumentChecklistItem item) {
        return new DocumentChecklistItemResponse(item.id(), item.code().value(), item.itemLabel(), item.grouping(),
                item.documentName());
    }
}
