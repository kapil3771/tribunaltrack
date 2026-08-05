package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.infra.persistence.CaseStakeholderJpaRepository;
import com.tribunaltrack.caseregistry.infra.persistence.mapper.CaseStakeholderPersistenceMapper;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA adapter implementing the {@link CaseStakeholderRepository} domain port. */
@Repository
public class CaseStakeholderRepositoryAdapter implements CaseStakeholderRepository {

    private final CaseStakeholderJpaRepository jpa;

    public CaseStakeholderRepositoryAdapter(CaseStakeholderJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public CaseStakeholder save(CaseStakeholder stakeholder) {
        return CaseStakeholderPersistenceMapper.toDomain(
                jpa.save(CaseStakeholderPersistenceMapper.toNewEntity(stakeholder)));
    }

    @Override
    public List<CaseStakeholder> findByCaseId(Long caseId) {
        return jpa.findByCaseId(caseId).stream()
                .map(CaseStakeholderPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public List<CaseStakeholder> findByPersonId(Long personId) {
        return jpa.findByPersonId(personId).stream()
                .map(CaseStakeholderPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public boolean exists(Long caseId, Long personId, StakeholderRole role) {
        return jpa.existsByCaseIdAndPersonIdAndRole(caseId, personId, role.name());
    }

    @Override
    @Transactional
    public void delete(Long caseId, Long personId, StakeholderRole role) {
        jpa.deleteByCaseIdAndPersonIdAndRole(caseId, personId, role.name());
    }
}
