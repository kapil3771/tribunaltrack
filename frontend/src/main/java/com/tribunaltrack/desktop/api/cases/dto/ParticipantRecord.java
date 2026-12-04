package com.tribunaltrack.desktop.api.cases.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Case-participant assignment projection returned by the participant endpoints. Mirrors the
 * backend {@code caseregistry.api.dto.ParticipantResponse} record.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ParticipantRecord(
        Long id,
        Long caseId,
        Long userId,
        String participantRole,
        Long insurancePolicyId,
        Long personId,
        String verificationStatus,
        Long assignedBy,
        Instant assignedAt,
        Instant revokedAt,
        boolean active) {
}
