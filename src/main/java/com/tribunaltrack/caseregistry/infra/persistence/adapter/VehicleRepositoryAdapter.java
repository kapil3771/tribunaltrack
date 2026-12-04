package com.tribunaltrack.caseregistry.infra.persistence.adapter;

import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import com.tribunaltrack.caseregistry.infra.persistence.VehicleJpaEntity;
import com.tribunaltrack.caseregistry.infra.persistence.VehicleJpaRepository;
import com.tribunaltrack.caseregistry.infra.persistence.mapper.VehiclePersistenceMapper;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** JPA adapter implementing the {@link VehicleRepository} domain port. */
@Repository
public class VehicleRepositoryAdapter implements VehicleRepository {

    private final VehicleJpaRepository jpa;

    public VehicleRepositoryAdapter(VehicleJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Vehicle save(Vehicle vehicle) {
        VehicleJpaEntity entity;
        if (vehicle.id() == null) {
            entity = VehiclePersistenceMapper.toNewEntity(vehicle);
        } else {
            entity = jpa.findById(vehicle.id())
                    .orElseGet(() -> VehiclePersistenceMapper.toNewEntity(vehicle));
            VehiclePersistenceMapper.applyToEntity(vehicle, entity);
        }
        return VehiclePersistenceMapper.toDomain(jpa.save(entity));
    }

    @Override
    public Optional<Vehicle> findById(Long id) {
        return jpa.findById(id).map(VehiclePersistenceMapper::toDomain);
    }

    @Override
    public List<Vehicle> findByCaseId(Long caseId) {
        return jpa.findByCaseId(caseId).stream().map(VehiclePersistenceMapper::toDomain).toList();
    }

    @Override
    public boolean existsByCaseIdAndRegistration(
            Long caseId, RegistrationNumber registrationNumber) {
        return jpa.existsByCaseIdAndRegistrationNumber(caseId, registrationNumber.value());
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }
}
