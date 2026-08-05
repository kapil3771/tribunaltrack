package com.tribunaltrack.caseregistry.app.support;

import com.tribunaltrack.caseregistry.domain.model.CaseStakeholder;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** In-memory {@link CaseStakeholderRepository} fake for unit tests. */
public class InMemoryCaseStakeholderRepository implements CaseStakeholderRepository {

    private final Set<CaseStakeholder> store = new LinkedHashSet<>();

    @Override
    public CaseStakeholder save(CaseStakeholder stakeholder) {
        store.add(stakeholder);
        return stakeholder;
    }

    @Override
    public List<CaseStakeholder> findByCaseId(Long caseId) {
        return store.stream().filter(s -> s.caseId().equals(caseId)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public List<CaseStakeholder> findByPersonId(Long personId) {
        return store.stream().filter(s -> s.personId().equals(personId)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public boolean exists(Long caseId, Long personId, StakeholderRole role) {
        return store.contains(CaseStakeholder.of(caseId, personId, role));
    }

    @Override
    public void delete(Long caseId, Long personId, StakeholderRole role) {
        store.remove(CaseStakeholder.of(caseId, personId, role));
    }
}
