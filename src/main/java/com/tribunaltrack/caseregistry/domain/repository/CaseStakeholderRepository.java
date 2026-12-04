package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import java.util.List;

/**
 * Repository port for the {@link CaseStakeholder} junction linking persons to a
 * case under a {@link StakeholderRole}.
 */
public interface CaseStakeholderRepository {

    CaseStakeholder save(CaseStakeholder stakeholder);

    List<CaseStakeholder> findByCaseId(Long caseId);

    List<CaseStakeholder> findByPersonId(Long personId);

    boolean exists(Long caseId, Long personId, StakeholderRole role);

    void delete(Long caseId, Long personId, StakeholderRole role);
}
