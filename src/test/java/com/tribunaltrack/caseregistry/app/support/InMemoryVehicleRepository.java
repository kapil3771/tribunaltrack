package com.tribunaltrack.caseregistry.app.support;

import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/** In-memory {@link VehicleRepository} fake for unit tests. */
public class InMemoryVehicleRepository implements VehicleRepository {

    private final Map<Long, Vehicle> store = new LinkedHashMap<>();
    private final AtomicLong sequence = new AtomicLong(0);

    @Override
    public Vehicle save(Vehicle vehicle) {
        Long id = vehicle.id() == null ? sequence.incrementAndGet() : vehicle.id();
        Vehicle persisted = Vehicle.rehydrate(
                id,
                vehicle.caseId(),
                vehicle.registrationNumber(),
                vehicle.isOffending(),
                vehicle.driverPersonId(),
                vehicle.ownerPersonId());
        store.put(id, persisted);
        return persisted;
    }

    @Override
    public Optional<Vehicle> findById(Long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<Vehicle> findByCaseId(Long caseId) {
        return store.values().stream().filter(v -> v.caseId().equals(caseId)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    @Override
    public boolean existsByCaseIdAndRegistration(Long caseId, RegistrationNumber registrationNumber) {
        return store.values().stream()
                .anyMatch(v -> v.caseId().equals(caseId)
                        && registrationNumber.equals(v.registrationNumber()));
    }

    @Override
    public void deleteById(Long id) {
        store.remove(id);
    }
}
