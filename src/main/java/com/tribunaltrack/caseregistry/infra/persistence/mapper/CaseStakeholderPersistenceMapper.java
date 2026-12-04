package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.infra.persistence.CaseStakeholderJpaEntity;

/**
 * Maps between the immutable {@link CaseStakeholder} value link and its
 * {@link CaseStakeholderJpaEntity} junction row.
 */
public final class CaseStakeholderPersistenceMapper {

    private CaseStakeholderPersistenceMapper() {
    }

    public static CaseStakeholder toDomain(CaseStakeholderJpaEntity entity) {
        return CaseStakeholder.of(
                entity.getCaseId(), entity.getPersonId(), StakeholderRole.from(entity.getRole()));
    }

    public static CaseStakeholderJpaEntity toNewEntity(CaseStakeholder stakeholder) {
        CaseStakeholderJpaEntity entity = new CaseStakeholderJpaEntity();
        entity.setCaseId(stakeholder.caseId());
        entity.setPersonId(stakeholder.personId());
        entity.setRole(stakeholder.role().name());
        return entity;
    }
}
