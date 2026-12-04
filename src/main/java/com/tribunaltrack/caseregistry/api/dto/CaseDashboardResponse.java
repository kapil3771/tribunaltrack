package com.tribunaltrack.caseregistry.api.dto;

import java.util.List;

/**
 * Aggregated case dashboard (Blueprint §5 Cases/{id}/Dashboard GET): the case core
 * plus its stakeholders, vehicles and insurance policies in one projection.
 */
public record CaseDashboardResponse(
        CaseResponse caseDetails,
        List<PersonResponse> persons,
        List<StakeholderResponse> stakeholders,
        List<VehicleResponse> vehicles,
        List<InsurancePolicyResponse> policies) {
}
