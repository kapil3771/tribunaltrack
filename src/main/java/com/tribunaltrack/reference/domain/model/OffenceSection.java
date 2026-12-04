package com.tribunaltrack.reference.domain.model;

import com.tribunaltrack.reference.domain.vo.CatalogueCode;
import com.tribunaltrack.shared.exception.ValidationException;

/**
 * One printed offence — the Blueprint §2 {@code OffenceSection} catalogue
 * (DD §80.1, the IPC 1860 + Motor Vehicles Act 1988 list on Form VII).
 *
 * <p>The catalogue identity is the DD-stated key (label + section +
 * description). {@code sectionReference} is deliberately not unique: Section 184
 * appears at labels r and s with different descriptions and once more inside the
 * composite at label o.
 *
 * <p>{@code offenceDescription} is nullable for exactly the two printed
 * "Any other offence" rows, whose description is free text captured at
 * {@code DAROffence.OtherOffenceDetails} (DD §80.1) rather than a printed value.
 *
 * <p>Read-only master data: {@code statute}, {@code sectionReference} and
 * {@code offenceDescription} hold the authoritative printed text verbatim.
 */
public record OffenceSection(Long id, CatalogueCode code, String statute, String itemLabel,
        String sectionReference, String offenceDescription, int sortOrder) {

    public OffenceSection {
        if (id == null) {
            throw new ValidationException("Offence section id is required");
        }
        if (code == null) {
            throw new ValidationException("Offence section code is required");
        }
        if (statute == null || statute.isBlank()) {
            throw new ValidationException("Offence section statute is required");
        }
        if (itemLabel == null || itemLabel.isBlank()) {
            throw new ValidationException("Offence section item label is required");
        }
        if (sectionReference == null || sectionReference.isBlank()) {
            throw new ValidationException("Offence section reference is required");
        }
        if (sortOrder < 0) {
            throw new ValidationException("Offence section sort order must not be negative");
        }
    }
}
