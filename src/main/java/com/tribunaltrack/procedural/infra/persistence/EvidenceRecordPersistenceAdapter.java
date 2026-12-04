package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.procedural.domain.model.EvidenceRecord;
import com.tribunaltrack.procedural.domain.repository.EvidenceRecordRepository;
import com.tribunaltrack.procedural.domain.vo.EvidenceType;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class EvidenceRecordPersistenceAdapter implements EvidenceRecordRepository {

    private final EvidenceRecordJpaRepository jpa;

    public EvidenceRecordPersistenceAdapter(EvidenceRecordJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public EvidenceRecord save(EvidenceRecord evidence) {
        EvidenceRecordJpaEntity entity = evidence.id() == null
                ? new EvidenceRecordJpaEntity() : jpa.findById(evidence.id()).orElseThrow();
        entity.caseId = evidence.caseId();
        entity.hearingId = evidence.hearingId();
        entity.evidenceType = evidence.evidenceType().name();
        entity.title = evidence.title();
        entity.description = evidence.description();
        entity.exhibitMark = evidence.exhibitMark();
        entity.source = evidence.source();
        entity.referenceDocumentId = evidence.referenceDocumentId();
        entity.recordedOn = evidence.recordedOn();
        entity.recordedBy = evidence.recordedBy();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<EvidenceRecord> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<EvidenceRecord> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    private EvidenceRecord toDomain(EvidenceRecordJpaEntity entity) {
        return EvidenceRecord.rehydrate(
                entity.getId(), entity.caseId, entity.hearingId,
                EvidenceType.valueOf(entity.evidenceType), entity.title, entity.description,
                entity.exhibitMark, entity.source, entity.referenceDocumentId, entity.recordedOn,
                entity.recordedBy, entity.getCreatedAt());
    }
}
