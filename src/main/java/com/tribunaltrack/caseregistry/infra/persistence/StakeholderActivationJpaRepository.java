package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

/** Spring Data JPA repository for {@link StakeholderActivationJpaEntity}. */
public interface StakeholderActivationJpaRepository
        extends JpaRepository<StakeholderActivationJpaEntity, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<StakeholderActivationJpaEntity> findByTokenHash(String tokenHash);

    List<StakeholderActivationJpaEntity> findByCaseId(Long caseId);

    boolean existsByCaseIdAndPersonIdAndParticipantRoleAndStatus(
            Long caseId, Long personId, String participantRole, String status);
}
