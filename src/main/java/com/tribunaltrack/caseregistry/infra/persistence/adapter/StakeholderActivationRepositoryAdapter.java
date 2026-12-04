package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.StakeholderActivation;
import com.tribunaltrack.caseregistry.domain.repository.StakeholderActivationRepository;
import com.tribunaltrack.caseregistry.domain.vo.ActivationStatus;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.infra.persistence.StakeholderActivationJpaEntity;
import com.tribunaltrack.caseregistry.infra.persistence.StakeholderActivationJpaRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** JPA adapter implementing the {@link StakeholderActivationRepository} domain port. */
@Repository
public class StakeholderActivationRepositoryAdapter implements StakeholderActivationRepository {

    private final StakeholderActivationJpaRepository jpa;

    public StakeholderActivationRepositoryAdapter(StakeholderActivationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public StakeholderActivation save(StakeholderActivation activation) {
        StakeholderActivationJpaEntity entity;
        if (activation.id() == null) {
            entity = new StakeholderActivationJpaEntity();
        } else {
            entity = jpa.findById(activation.id())
                    .orElseGet(StakeholderActivationJpaEntity::new);
        }
        entity.setCaseId(activation.caseId());
        entity.setPersonId(activation.personId());
        entity.setParticipantRole(activation.participantRole().name());
        entity.setUsername(activation.username());
        entity.setTokenHash(activation.tokenHash());
        entity.setStatus(activation.status().name());
        entity.setAttempts(activation.attempts());
        entity.setMaxAttempts(activation.maxAttempts());
        entity.setExpiresAt(activation.expiresAt());
        entity.setConsumedAt(activation.consumedAt());
        entity.setConsumedUserId(activation.consumedUserId());
        entity.setIssuedBy(activation.createdBy());
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<StakeholderActivation> findByTokenHash(String tokenHash) {
        return jpa.findByTokenHash(tokenHash).map(this::toDomain);
    }

    @Override
    public List<StakeholderActivation> findByCaseId(Long caseId) {
        return jpa.findByCaseId(caseId).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsPending(Long caseId, Long personId, String participantRole) {
        return jpa.existsByCaseIdAndPersonIdAndParticipantRoleAndStatus(
                caseId, personId, participantRole, ActivationStatus.PENDING.name());
    }

    private StakeholderActivation toDomain(StakeholderActivationJpaEntity e) {
        return StakeholderActivation.rehydrate(
                e.getId(), e.getCaseId(), e.getPersonId(),
                ParticipantRole.valueOf(e.getParticipantRole()), e.getUsername(), e.getTokenHash(),
                ActivationStatus.valueOf(e.getStatus()), e.getAttempts(), e.getMaxAttempts(),
                e.getExpiresAt(), e.getConsumedAt(), e.getConsumedUserId(), e.getIssuedBy());
    }
}
