package com.tribunaltrack.caseregistry.infra.persistence.mapper;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.ClosureBasis;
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
        ClosureBasis closureBasis = entity.getClosureBasis() == null
                ? null
                : ClosureBasis.from(entity.getClosureBasis());
        CaseStatus statusBeforeClosure = entity.getStatusBeforeClosure() == null
                ? null
                : CaseStatus.from(entity.getStatusBeforeClosure());
        return Case.rehydrate(
                entity.getId(),
                fir,
                entity.getAccidentDate(),
                entity.getAccidentTime(),
                entity.getAccidentPlace(),
                nature,
                CaseStatus.from(entity.getCurrentStatus()),
                entity.getCreatedBy(),
                closureBasis,
                entity.getClosureEvidenceReference(),
                entity.getClosureReason(),
                entity.getClosedAt(),
                statusBeforeClosure,
                entity.getRevivedAt(),
                entity.getRevivalOrderReference());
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
        entity.setClosureBasis(
                caseEntity.closureBasis() == null ? null : caseEntity.closureBasis().name());
        entity.setClosureEvidenceReference(caseEntity.closureEvidenceReference());
        entity.setClosureReason(caseEntity.closureReason());
        entity.setClosedAt(caseEntity.closedAt());
        entity.setStatusBeforeClosure(caseEntity.statusBeforeClosure() == null
                ? null
                : caseEntity.statusBeforeClosure().name());
        entity.setRevivedAt(caseEntity.revivedAt());
        entity.setRevivalOrderReference(caseEntity.revivalOrderReference());
    }
}
