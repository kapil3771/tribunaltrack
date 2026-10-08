package com.tribunaltrack.retention.infra.persistence;

import com.tribunaltrack.retention.domain.LegalHold;
import com.tribunaltrack.retention.domain.repository.LegalHoldRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class LegalHoldPersistenceAdapter implements LegalHoldRepository {

    private final LegalHoldJpaRepository jpa;

    public LegalHoldPersistenceAdapter(LegalHoldJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public LegalHold save(LegalHold hold) {
        LegalHoldJpaEntity entity = hold.id() == null ? new LegalHoldJpaEntity() : jpa.findById(hold.id()).orElseThrow();
        entity.subjectType = hold.subjectType();
        entity.subjectId = hold.subjectId();
        entity.reason = hold.reason();
        entity.placedBy = hold.placedBy();
        entity.placedAt = hold.placedAt();
        entity.releasedBy = hold.releasedBy();
        entity.releasedAt = hold.releasedAt();
        entity.releaseReason = hold.releaseReason();
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<LegalHold> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<LegalHold> findBySubject(String subjectType, String subjectId) {
        return jpa.findBySubjectTypeAndSubjectIdOrderByIdAsc(subjectType, subjectId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<LegalHold> findAll() {
        return jpa.findAll().stream().map(this::toDomain).toList();
    }

    private LegalHold toDomain(LegalHoldJpaEntity entity) {
        return new LegalHold(entity.getId(), entity.subjectType, entity.subjectId, entity.reason, entity.placedBy,
                entity.placedAt, entity.releasedBy, entity.releasedAt, entity.releaseReason);
    }
}
