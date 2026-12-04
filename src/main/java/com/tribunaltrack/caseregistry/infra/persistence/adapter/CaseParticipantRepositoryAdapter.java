package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.infra.persistence.CaseParticipantJpaEntity;
import com.tribunaltrack.caseregistry.infra.persistence.CaseParticipantJpaRepository;
import com.tribunaltrack.caseregistry.infra.persistence.mapper.CaseParticipantPersistenceMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** JPA adapter implementing the {@link CaseParticipantRepository} domain port. */
@Repository
public class CaseParticipantRepositoryAdapter implements CaseParticipantRepository {

    private final CaseParticipantJpaRepository jpa;

    public CaseParticipantRepositoryAdapter(CaseParticipantJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public CaseParticipant save(CaseParticipant participant) {
        CaseParticipantJpaEntity entity;
        if (participant.id() == null) {
            entity = CaseParticipantPersistenceMapper.toNewEntity(participant);
        } else {
            entity = jpa.findById(participant.id())
                    .orElseGet(() -> CaseParticipantPersistenceMapper.toNewEntity(participant));
            CaseParticipantPersistenceMapper.applyToEntity(participant, entity);
        }
        return CaseParticipantPersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<CaseParticipant> findById(Long id) {
        return jpa.findById(id).map(CaseParticipantPersistenceMapper::toDomain);
    }

    @Override
    public List<CaseParticipant> findByCaseId(Long caseId) {
        return jpa.findByCaseId(caseId).stream()
                .map(CaseParticipantPersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<CaseParticipant> findActive(Long caseId, Long userId, ParticipantRole role) {
        return jpa.findByCaseIdAndUserIdAndParticipantRoleAndRevokedAtIsNull(
                        caseId, userId, role.name())
                .map(CaseParticipantPersistenceMapper::toDomain);
    }

    @Override
    public boolean existsActive(Long caseId, Long userId) {
        return jpa.existsByCaseIdAndUserIdAndRevokedAtIsNull(caseId, userId);
    }

    @Override
    public List<Long> activeCaseIds(Long userId) {
        return jpa.findByUserIdAndRevokedAtIsNull(userId).stream()
                .map(CaseParticipantJpaEntity::getCaseId)
                .toList();
    }
}
