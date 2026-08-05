package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.infra.persistence.CaseJpaEntity;

/**
 * Maps between the {@link Case} aggregate and its {@link CaseJpaEntity} row.
 * Value objects are flattened to their persisted columns and re-parsed on the way
 * back so the domain invariants are re-asserted on rehydration.
 */
public final class CasePersistenceMapper {

    private CasePersistenceMapper() {
    }

    public static Case toDomain(CaseJpaEntity entity) {
        FirIdentifier fir = FirIdentifier.of(
                entity.getFirNumber(),
                entity.getFirDate(),
                entity.getPoliceStation(),
                entity.getSection());
        NatureOfAccident nature = entity.getNatureOfAccident() == null
                ? null
                : NatureOfAccident.from(entity.getNatureOfAccident());
        return Case.rehydrate(
                entity.getId(),
                fir,
                entity.getAccidentDate(),
                entity.getAccidentTime(),
                entity.getAccidentPlace(),
                nature,
                CaseStatus.from(entity.getCurrentStatus()));
    }

    public static CaseJpaEntity toNewEntity(Case caseEntity) {
        CaseJpaEntity entity = new CaseJpaEntity();
        applyToEntity(caseEntity, entity);
        return entity;
    }

    /** Copies mutable state from a domain case onto an already-managed entity. */
    public static void applyToEntity(Case caseEntity, CaseJpaEntity entity) {
        FirIdentifier fir = caseEntity.fir();
        entity.setFirNumber(fir.firNumber());
        entity.setFirDate(fir.firDate());
        entity.setPoliceStation(fir.policeStation());
        entity.setSection(fir.section());
        entity.setAccidentDate(caseEntity.accidentDate());
        entity.setAccidentTime(caseEntity.accidentTime());
        entity.setAccidentPlace(caseEntity.accidentPlace());
        entity.setNatureOfAccident(
                caseEntity.natureOfAccident() == null ? null : caseEntity.natureOfAccident().name());
        entity.setCurrentStatus(caseEntity.status().name());
    }
}
