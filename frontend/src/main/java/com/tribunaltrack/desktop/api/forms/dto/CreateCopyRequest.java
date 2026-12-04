package com.tribunaltrack.desktop.api.forms.dto;

/**
 * Request body for {@code POST /api/v1/forms/{submissionId}/copies}. Mirrors the backend
 * {@code forms.api.dto.CreateFormCopyRequest}: {@code recipientUserId} is required for an
 * {@code INTERNAL_USER} copy and omitted for an {@code EXTERNAL_PARTY} copy.
 */
public record CreateCopyRequest(
        String recipientKind,
        Long recipientUserId,
        String recipientLabel) {

    public static CreateCopyRequest internal(long recipientUserId, String recipientLabel) {
        return new CreateCopyRequest("INTERNAL_USER", recipientUserId, recipientLabel);
    }

    public static CreateCopyRequest external(String recipientLabel) {
        return new CreateCopyRequest("EXTERNAL_PARTY", null, recipientLabel);
    }
}
