package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import java.util.List;
import java.util.Optional;

/** Repository port for explicit {@link CaseParticipant} assignments. */
public interface CaseParticipantRepository {

    CaseParticipant save(CaseParticipant participant);

    Optional<CaseParticipant> findById(Long id);

    List<CaseParticipant> findByCaseId(Long caseId);

    /** The single active assignment for a user in a role on a case, if any. */
    Optional<CaseParticipant> findActive(Long caseId, Long userId, ParticipantRole role);

    /** Whether the user has any active assignment (INSURER or SLSA) on the case. */
    boolean existsActive(Long caseId, Long userId);

    /** Case ids on which the user has any active assignment. */
    List<Long> activeCaseIds(Long userId);

    /**
     * A repository that knows of no assignments. Used by collaborator
     * constructors that do not resolve participant links (unit tests, and the
     * legacy one-argument {@code CaseAccessService} constructor); the Spring
     * bean always uses the JPA-backed adapter.
     */
    static CaseParticipantRepository empty() {
        return new CaseParticipantRepository() {
            @Override
            public CaseParticipant save(CaseParticipant participant) {
                throw new UnsupportedOperationException("Participant assignments are not configured");
            }

            @Override
            public Optional<CaseParticipant> findById(Long id) {
                return Optional.empty();
            }

            @Override
            public List<CaseParticipant> findByCaseId(Long caseId) {
                return List.of();
            }

            @Override
            public Optional<CaseParticipant> findActive(Long caseId, Long userId, ParticipantRole role) {
                return Optional.empty();
            }

            @Override
            public boolean existsActive(Long caseId, Long userId) {
                return false;
            }

            @Override
            public List<Long> activeCaseIds(Long userId) {
                return List.of();
            }
        };
    }
}
