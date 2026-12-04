package com.tribunaltrack.caseregistry.domain.repository;

import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import java.util.List;
import java.util.Optional;

/** Repository port for {@link Vehicle} entities scoped to a case. */
public interface VehicleRepository {

    Vehicle save(Vehicle vehicle);

    Optional<Vehicle> findById(Long id);

    List<Vehicle> findByCaseId(Long caseId);

    boolean existsByCaseIdAndRegistration(Long caseId, RegistrationNumber registrationNumber);

    void deleteById(Long id);
}
