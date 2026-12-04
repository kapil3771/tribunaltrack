package com.tribunaltrack.desktop.api.cases.dto;

/**
 * Request body for {@code POST /api/v1/cases/{caseId}/stakeholders}. Mirrors the backend
 * {@code CreateStakeholderRequest}: a role and name are required; identity and contact
 * details may be supplied later when they are not yet available. A newly recorded
 * stakeholder is always {@code UNVERIFIED} until registry staff verify it.
 */
public record CreateStakeholderRequest(
        String role,
        String name,
        String address,
        String mobile,
        String email,
        String aadhaar,
        String pan) {
}
