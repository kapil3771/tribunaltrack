package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link CaseParticipantJpaEntity}. */
public interface CaseParticipantJpaRepository
        extends JpaRepository<CaseParticipantJpaEntity, Long> {

    List<CaseParticipantJpaEntity> findByCaseId(Long caseId);

    Optional<CaseParticipantJpaEntity> findByCaseIdAndUserIdAndParticipantRoleAndRevokedAtIsNull(
            Long caseId, Long userId, String participantRole);

    boolean existsByCaseIdAndUserIdAndRevokedAtIsNull(Long caseId, Long userId);

    List<CaseParticipantJpaEntity> findByUserIdAndRevokedAtIsNull(Long userId);
}
