package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Contact/name correction preserves sensitive identifiers and records an encrypted before/after history. */
public record CorrectStakeholderRequest(@NotBlank String name, String address, String mobile, String email,
        @NotBlank @Size(max = 1000) String reason, @NotNull Long evidenceDocumentId) {}
