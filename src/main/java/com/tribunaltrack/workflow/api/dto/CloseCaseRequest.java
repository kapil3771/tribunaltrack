package com.tribunaltrack.workflow.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Close a case for one of the approved bases, with the evidence/order relied on. */
public record CloseCaseRequest(
        @NotBlank String basis,
        @NotBlank @Size(max = 500) String evidenceReference,
        @Size(max = 1000) String reason) {
}
