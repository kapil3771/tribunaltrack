package com.tribunaltrack.forms.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Routes a statutory form copy. {@code recipientUserId} is required for an
 * {@code INTERNAL_USER} copy and must be absent for an {@code EXTERNAL_PARTY}
 * copy.
 */
public record CreateFormCopyRequest(
        @NotBlank(message = "recipientKind is required") String recipientKind,
        Long recipientUserId,
        @NotBlank(message = "recipientLabel is required") @Size(max = 200) String recipientLabel) {
}
