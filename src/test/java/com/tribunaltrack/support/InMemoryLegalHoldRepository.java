package com.tribunaltrack.support;

import com.tribunaltrack.retention.domain.LegalHold;
import com.tribunaltrack.retention.domain.repository.LegalHoldRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory {@link LegalHoldRepository} for unit tests. */
public class InMemoryLegalHoldRepository implements LegalHoldRepository {

    private final AtomicLong sequence = new AtomicLong();
    private final Map<Long, LegalHold> holds = new ConcurrentHashMap<>();

    @Override
    public LegalHold save(LegalHold hold) {
        LegalHold stored = hold.id() == null ? hold.withId(sequence.incrementAndGet()) : hold;
        holds.put(stored.id(), stored);
        return stored;
    }

    @Override
    public Optional<LegalHold> findById(Long id) {
        return Optional.ofNullable(holds.get(id));
    }

    @Override
    public List<LegalHold> findBySubject(String subjectType, String subjectId) {
        return holds.values().stream()
                .filter(h -> h.subjectType().equals(subjectType) && h.subjectId().equals(subjectId))
                .sorted(Comparator.comparing(LegalHold::id))
                .toList();
    }

    @Override
    public List<LegalHold> findAll() {
        return holds.values().stream().sorted(Comparator.comparing(LegalHold::id)).toList();
    }
}
