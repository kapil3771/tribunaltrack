package com.tribunaltrack.procedural.infra.persistence;

import com.tribunaltrack.procedural.domain.model.ExaminationRecord;
import com.tribunaltrack.procedural.domain.repository.ExaminationRecordRepository;
import com.tribunaltrack.procedural.domain.vo.ExaminationType;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class ExaminationRecordPersistenceAdapter implements ExaminationRecordRepository {

    private final ExaminationRecordJpaRepository jpa;

    public ExaminationRecordPersistenceAdapter(ExaminationRecordJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public ExaminationRecord save(ExaminationRecord examination) {
        ExaminationRecordJpaEntity entity = examination.id() == null
                ? new ExaminationRecordJpaEntity() : jpa.findById(examination.id()).orElseThrow();
        entity.caseId = examination.caseId();
        entity.hearingId = examination.hearingId();
        entity.examinationType = examination.examinationType().name();
        entity.personId = examination.personId();
        entity.witnessName = examination.witnessName();
        entity.summary = examination.summary();
        entity.conductedOn = examination.conductedOn();
        entity.conductedBy = examination.conductedBy();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<ExaminationRecord> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<ExaminationRecord> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    private ExaminationRecord toDomain(ExaminationRecordJpaEntity entity) {
        return ExaminationRecord.rehydrate(
                entity.getId(), entity.caseId, entity.hearingId,
                ExaminationType.valueOf(entity.examinationType), entity.personId,
                entity.witnessName, entity.summary, entity.conductedOn, entity.conductedBy,
                entity.getCreatedAt());
    }
}
