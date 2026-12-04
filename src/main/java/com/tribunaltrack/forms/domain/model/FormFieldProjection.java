package com.tribunaltrack.forms.domain.model;

/** Searchable flattened field projected from the legally faithful raw payload. */
public record FormFieldProjection(String fieldPath, String valueType, String valueText) {
}
