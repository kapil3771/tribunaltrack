package com.tribunaltrack.caseregistry.infra.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data JPA repository for {@link CaseStakeholderJpaEntity}. */
public interface CaseStakeholderJpaRepository
        extends JpaRepository<CaseStakeholderJpaEntity, CaseStakeholderId> {

    List<CaseStakeholderJpaEntity> findByCaseId(Long caseId);

    List<CaseStakeholderJpaEntity> findByPersonId(Long personId);

    boolean existsByCaseIdAndPersonIdAndRole(Long caseId, Long personId, String role);

    void deleteByCaseIdAndPersonIdAndRole(Long caseId, Long personId, String role);
}
