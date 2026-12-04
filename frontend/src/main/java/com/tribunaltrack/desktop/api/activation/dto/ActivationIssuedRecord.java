package com.tribunaltrack.desktop.api.activation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/** One-time activation code returned to the issuing staff member. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActivationIssuedRecord(
        Long activationId,
        String code,
        String username,
        String participantRole,
        Long caseId,
        Long personId,
        Instant expiresAt) {
}
