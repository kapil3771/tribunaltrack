package com.tribunaltrack.desktop.api.workflow.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;

/**
 * Deadline-extension payload mirroring the frozen backend
 * {@code workflow.api.dto.CreateExtensionRequest} ({@code POST /api/v1/cases/{caseId}/extensions}).
 *
 * <p>{@code deadlineId} and {@code requestedDate} are required; the backend also requires the
 * requested date to be in the future and after the deadline's current due date, and restricts
 * extensions to IAR/DAR deadlines. {@code justification} is required by the domain (non-blank,
 * at most 2000 characters) and is omitted from the JSON body when null or blank.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CreateExtensionRequest(
        Long deadlineId,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate requestedDate,
        String justification) {

    public CreateExtensionRequest {
        justification = (justification == null || justification.isBlank()) ? null : justification.trim();
    }
}
