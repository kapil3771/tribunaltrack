package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;

/** Stakeholder-link projection: which person holds which role on a case. */
public record StakeholderResponse(Long caseId, Long personId, String role) {

    public static StakeholderResponse from(CaseStakeholder link) {
        return new StakeholderResponse(link.caseId(), link.personId(), link.role().name());
    }
}
