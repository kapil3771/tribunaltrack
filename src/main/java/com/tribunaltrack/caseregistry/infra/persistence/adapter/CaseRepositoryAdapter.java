package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.infra.persistence.CaseJpaEntity;
import com.tribunaltrack.caseregistry.infra.persistence.CaseJpaRepository;
import com.tribunaltrack.caseregistry.infra.persistence.mapper.CasePersistenceMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** JPA adapter implementing the {@link CaseRepository} domain port. */
@Repository
public class CaseRepositoryAdapter implements CaseRepository {

    private final CaseJpaRepository jpa;

    public CaseRepositoryAdapter(CaseJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Case save(Case caseEntity) {
        CaseJpaEntity entity;
        if (caseEntity.id() == null) {
            entity = CasePersistenceMapper.toNewEntity(caseEntity);
        } else {
            entity = jpa.findById(caseEntity.id())
                    .orElseGet(() -> CasePersistenceMapper.toNewEntity(caseEntity));
            CasePersistenceMapper.applyToEntity(caseEntity, entity);
        }
        return CasePersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Case> findById(Long id) {
        return jpa.findById(id).map(CasePersistenceMapper::toDomain);
    }

    @Override
    public Optional<Case> findByIdForUpdate(Long id) {
        return jpa.findByIdForUpdate(id).map(CasePersistenceMapper::toDomain);
    }

    @Override
    public Optional<Case> findByFir(FirIdentifier fir) {
        return jpa.findByFirNumberAndPoliceStation(fir.firNumber(), fir.policeStation())
                .map(CasePersistenceMapper::toDomain);
    }

    @Override
    public List<Case> findAll() {
        return jpa.findAll().stream().map(CasePersistenceMapper::toDomain).toList();
    }

    @Override
    public boolean existsByFir(FirIdentifier fir) {
        return jpa.existsByFirNumberAndPoliceStation(fir.firNumber(), fir.policeStation());
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
