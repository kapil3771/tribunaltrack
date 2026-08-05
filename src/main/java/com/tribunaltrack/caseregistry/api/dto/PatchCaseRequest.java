package com.tribunaltrack.caseregistry.api.dto;

/**
 * Partial case update (Blueprint §5 Cases PATCH). Currently the registration
 * status is the only patchable field; null leaves it unchanged. Status is a
 * {@code CaseStatus} name (DRAFT/REGISTERED — Case Registry owns only these; the
 * downstream statutory state machine belongs to the Workflow context).
 */
public record PatchCaseRequest(String status) {
}
