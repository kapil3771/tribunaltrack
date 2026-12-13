package com.tribunaltrack.caseregistry.app.support;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** In-memory {@link CaseRepository} fake for unit tests (no Spring, no DB). */
public class InMemoryCaseRepository implements CaseRepository {

    private final Map<Long, Case> store = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Case save(Case caseEntity) {
        Long id = caseEntity.id() == null ? sequence.incrementAndGet() : caseEntity.id();
        String createdBy = caseEntity.createdBy() != null ? caseEntity.createdBy() : currentUsername();
        Case persisted = Case.rehydrate(
                id,
                caseEntity.fir(),
                caseEntity.accidentDate(),
                caseEntity.accidentTime(),
                caseEntity.accidentPlace(),
                caseEntity.natureOfAccident(),
                caseEntity.status(),
                createdBy);
        store.put(id, persisted);
        return persisted;
    }

    private static String currentUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        if (authentication.getPrincipal() instanceof AuthenticatedPrincipal principal) {
            return principal.username();
        }
        String name = authentication.getName();
        return name == null || name.isBlank() ? null : name;
    }

    @Override
    public Optional<Case> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Optional<Case> findByIdForUpdate(Long id) {
        return findById(id);
    }

    @Override
    public Optional<Case> findByFir(FirIdentifier fir) {
        return store.values().stream().filter(c -> c.fir().equals(fir)).findFirst();
    }

    @Override
    public List<Case> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public boolean existsByFir(FirIdentifier fir) {
        return store.values().stream().anyMatch(c -> c.fir().equals(fir));
    }

    @Override
    public void deleteById(Long id) {
        store.remove(id);
    }
}
