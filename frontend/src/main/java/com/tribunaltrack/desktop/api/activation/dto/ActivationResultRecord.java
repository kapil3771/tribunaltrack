package com.tribunaltrack.desktop.api.activation.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Result of exchanging an activation code for credentials. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ActivationResultRecord(
        Long userId,
        String username,
        String participantRole,
        Long caseId) {
}
