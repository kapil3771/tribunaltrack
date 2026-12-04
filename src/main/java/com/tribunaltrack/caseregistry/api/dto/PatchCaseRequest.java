package com.tribunaltrack.caseregistry.api.dto;

/**
 * Partial case update (Blueprint §5 Cases PATCH). Lifecycle status is
 * intentionally <em>not</em> patchable through the Case Registry: a non-null
 * {@code status} is rejected and callers must use the workflow transition
 * endpoint ({@code POST /api/v1/cases/{id}/workflow/transitions}) so legal
 * transitions, gates, and compliance logging are enforced. A null status leaves
 * the case unchanged.
 */
public record PatchCaseRequest(String status) {
}
