package com.tribunaltrack.reference.api.dto;

import com.tribunaltrack.reference.domain.model.OffenceSection;

/**
 * One printed offence catalogue entry (DD §80.1), preserving the DD-stated
 * identity (statute + item label + section reference + description).
 *
 * <p>{@code offenceDescription} is absent only for the two printed
 * "Any other offence" rows, whose free text is captured on the DAR itself.
 */
public record OffenceSectionResponse(Long id, String code, String statute, String itemLabel,
        String sectionReference, String offenceDescription) {

    public static OffenceSectionResponse from(OffenceSection offenceSection) {
        return new OffenceSectionResponse(offenceSection.id(), offenceSection.code().value(),
                offenceSection.statute(), offenceSection.itemLabel(), offenceSection.sectionReference(),
                offenceSection.offenceDescription());
    }
}
