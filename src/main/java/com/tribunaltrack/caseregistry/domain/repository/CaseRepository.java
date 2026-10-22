package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import java.util.List;
import java.util.Optional;

/**
 * Repository port for {@link Case} aggregate persistence (Hexagonal Architecture
 * outbound port). Implemented by infra adapter.
 */
public interface CaseRepository {

    Case save(Case caseEntity);

    Optional<Case> findById(Long id);

    /** Locks this case until the surrounding write transaction completes. */
    Optional<Case> findByIdForUpdate(Long id);

    Optional<Case> findByFir(FirIdentifier fir);

    List<Case> findAll();

    boolean existsByFir(FirIdentifier fir);

    void deleteById(Long id);
}
