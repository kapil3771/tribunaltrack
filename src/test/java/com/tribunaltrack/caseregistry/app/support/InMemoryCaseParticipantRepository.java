package com.tribunaltrack.caseregistry.app.support;

import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory {@link CaseParticipantRepository} fake for unit tests. */
public class InMemoryCaseParticipantRepository implements CaseParticipantRepository {

    private final Map<Long, CaseParticipant> store = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public CaseParticipant save(CaseParticipant participant) {
        if (participant.id() == null) {
            CaseParticipant persisted = CaseParticipant.rehydrate(
                    sequence.incrementAndGet(),
                    participant.caseId(),
                    participant.userId(),
                    participant.role(),
                    participant.insurancePolicyId(),
                    participant.personId(),
                    participant.verificationStatus(),
                    participant.assignedBy(),
                    participant.assignedAt(),
                    participant.revokedAt());
            store.put(persisted.id(), persisted);
            return persisted;
        }
        store.put(participant.id(), participant);
        return participant;
    }

    @Override
    public Optional<CaseParticipant> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<CaseParticipant> findByCaseId(Long caseId) {
        return store.values().stream().filter(p -> p.caseId().equals(caseId)).toList();
    }

    @Override
    public Optional<CaseParticipant> findActive(Long caseId, Long userId, ParticipantRole role) {
        return store.values().stream()
                .filter(CaseParticipant::isActive)
                .filter(p -> p.caseId().equals(caseId)
                        && p.userId().equals(userId)
                        && p.role() == role)
                .findFirst();
    }

    @Override
    public boolean existsActive(Long caseId, Long userId) {
        return store.values().stream()
                .anyMatch(p -> p.isActive() && p.caseId().equals(caseId) && p.userId().equals(userId));
    }

    @Override
    public List<Long> activeCaseIds(Long userId) {
        return store.values().stream()
                .filter(CaseParticipant::isActive)
                .filter(p -> p.userId().equals(userId))
                .map(CaseParticipant::caseId)
                .distinct()
                .toList();
    }
}
