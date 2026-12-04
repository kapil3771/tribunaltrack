package com.tribunaltrack.documents.api.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Visibility reclassification body (Patch E3). {@code insurancePolicyId} is
 * required exactly when {@code visibility} is {@code ASSIGNED_INSURER_POLICY}.
 */
public record ChangeDocumentVisibilityRequest(
        @NotBlank String visibility,
        Long insurancePolicyId) {
}
