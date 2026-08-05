package com.tribunaltrack.caseregistry.app.support;

import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory {@link InsurancePolicyRepository} fake for unit tests. */
public class InMemoryInsurancePolicyRepository implements InsurancePolicyRepository {

    private final Map<Long, InsurancePolicy> store = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public InsurancePolicy save(InsurancePolicy policy) {
        Long id = policy.id() == null ? sequence.incrementAndGet() : policy.id();
        InsurancePolicy persisted = InsurancePolicy.rehydrate(
                id,
                policy.caseId(),
                policy.vehicleId(),
                policy.policyNumber(),
                policy.period(),
                policy.insurerName(),
                policy.insurerAddress());
        store.put(id, persisted);
        return persisted;
    }

    @Override
    public Optional<InsurancePolicy> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<InsurancePolicy> findByCaseId(Long caseId) {
        return store.values().stream().filter(p -> p.caseId().equals(caseId)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public List<InsurancePolicy> findByVehicleId(Long vehicleId) {
        return store.values().stream()
                .filter(p -> vehicleId.equals(p.vehicleId()))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public boolean existsByPolicyNumber(String policyNumber) {
        return store.values().stream().anyMatch(p -> policyNumber.equals(p.policyNumber()));
    }

    @Override
    public void deleteById(Long id) {
        store.remove(id);
    }
}
