package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.StakeholderActivation;
import java.util.List;
import java.util.Optional;

/** Repository port for staff-issued stakeholder activation codes. */
public interface StakeholderActivationRepository {

    StakeholderActivation save(StakeholderActivation activation);

    Optional<StakeholderActivation> findByTokenHash(String tokenHash);

    List<StakeholderActivation> findByCaseId(Long caseId);

    boolean existsPending(Long caseId, Long personId, String participantRole);
}
