package com.tribunaltrack.postaward.infra.persistence;

import com.tribunaltrack.postaward.domain.model.PostAwardObligation;
import com.tribunaltrack.postaward.domain.repository.PostAwardObligationRepository;
import com.tribunaltrack.postaward.domain.vo.ObligationCategory;
import com.tribunaltrack.postaward.domain.vo.ObligationStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class PostAwardObligationPersistenceAdapter implements PostAwardObligationRepository {

    private final PostAwardObligationJpaRepository jpa;

    public PostAwardObligationPersistenceAdapter(PostAwardObligationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public PostAwardObligation save(PostAwardObligation obligation) {
        PostAwardObligationJpaEntity entity;
        if (obligation.id() == null) {
            entity = new PostAwardObligationJpaEntity();
        } else {
            entity = jpa.findById(obligation.id()).orElseThrow();
        }
        entity.caseId = obligation.caseId();
        entity.awardId = obligation.awardId();
        entity.category = obligation.category().name();
        entity.responsibleParty = obligation.responsibleParty().name();
        entity.recipient = obligation.recipient();
        entity.dueDate = obligation.dueDate();
        entity.dueDateSource = obligation.dueDateSource();
        entity.status = obligation.status().name();
        entity.submittedAt = obligation.submittedAt();
        entity.completedAt = obligation.completedAt();
        entity.evidenceReference = obligation.evidenceReference();
        entity.outcome = obligation.outcome();
        entity.cancellationReason = obligation.cancellationReason();
        entity.lastUpdatedBy = obligation.lastUpdatedBy();
        entity = jpa.save(entity);
        return toDomain(entity);
    }

    @Override
    public Optional<PostAwardObligation> findById(Long id) {
        return jpa.findById(id).map(this::toDomain);
    }

    @Override
    public List<PostAwardObligation> findByCaseId(Long caseId) {
        return jpa.findByCaseIdOrderByIdAsc(caseId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<PostAwardObligation> findByAwardId(Long awardId) {
        return jpa.findByAwardIdOrderByIdAsc(awardId).stream().map(this::toDomain).toList();
    }

    private PostAwardObligation toDomain(PostAwardObligationJpaEntity entity) {
        return PostAwardObligation.rehydrate(
                entity.getId(),
                entity.caseId,
                entity.awardId,
                ObligationCategory.of(entity.category),
                entity.recipient,
                entity.dueDate,
                entity.dueDateSource,
                ObligationStatus.valueOf(entity.status),
                entity.submittedAt,
                entity.completedAt,
                entity.evidenceReference,
                entity.outcome,
                entity.cancellationReason,
                null,
                entity.lastUpdatedBy,
                entity.getCreatedAt());
    }
}
