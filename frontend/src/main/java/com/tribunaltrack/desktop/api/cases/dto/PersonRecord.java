package com.tribunaltrack.desktop.api.cases.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Person projection returned by {@code GET /api/v1/cases/{caseId}/stakeholders/persons}.
 * Mirrors the backend {@code caseregistry.api.dto.PersonResponse}. Aadhaar is already
 * masked by the backend; PAN is emitted verbatim when present.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PersonRecord(
        Long id,
        Long caseId,
        String name,
        String address,
        String mobile,
        String email,
        String aadhaarMasked,
        String pan,
        String verificationStatus,
        Instant verifiedAt) {

    /** Whether registry staff have explicitly verified this record's identity. */
    public boolean isVerified() {
        return "VERIFIED".equalsIgnoreCase(verificationStatus);
    }
}
