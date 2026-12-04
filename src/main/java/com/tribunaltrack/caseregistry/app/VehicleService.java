package com.tribunaltrack.caseregistry.app;

import com.tribunaltrack.caseregistry.app.CaseCommands.VehicleDetails;
import com.tribunaltrack.caseregistry.domain.model.Vehicle;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.caseregistry.domain.vo.RegistrationNumber;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vehicle management (Blueprint §6 Case Registry {@code VehicleService}; §4
 * {@code vehicles} refs driver/owner persons, unique registration per case; DD
 * Business Domain 5, Form I item 8). Records vehicles within a case, enforces
 * per-case registration uniqueness, and binds driver/owner persons that belong to
 * the same case.
 */
@Service
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final PersonRepository personRepository;
    private final CaseAccessService caseAccessService;

    public VehicleService(
            VehicleRepository vehicleRepository,
            PersonRepository personRepository,
            CaseAccessService caseAccessService) {
        this.vehicleRepository = vehicleRepository;
        this.personRepository = personRepository;
        this.caseAccessService = caseAccessService;
    }

    /** Records a new vehicle within a case. */
    @Transactional
    public Vehicle addVehicle(Long caseId, VehicleDetails details) {
        requireCase(caseId);
        RegistrationNumber registration = parseRegistration(details.registrationNumber());
        if (registration != null
                && vehicleRepository.existsByCaseIdAndRegistration(caseId, registration)) {
            throw new ValidationException(
                    "Vehicle " + registration.value() + " is already recorded on this case");
        }
        Vehicle vehicle = Vehicle.record(caseId, registration, details.offending());
        bindPersons(vehicle, caseId, details);
        return vehicleRepository.save(vehicle);
    }

    @Transactional(readOnly = true)
    public List<Vehicle> listVehicles(Long caseId) {
        caseAccessService.requireCaseRead(caseId);
        return vehicleRepository.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public Vehicle getVehicle(Long caseId, Long vehicleId) {
        Vehicle vehicle = vehicleRepository
                .findById(vehicleId)
                .orElseThrow(() -> ResourceNotFoundException.of("Vehicle", vehicleId));
        caseAccessService.requireChildInCase(caseId, vehicle.caseId(), "Vehicle", vehicleId);
        caseAccessService.requireCaseRead(caseId);
        return vehicle;
    }

    /** Updates a vehicle's registration, offending flag and driver/owner bindings. */
    @Transactional
    public Vehicle updateVehicle(Long caseId, Long vehicleId, VehicleDetails details) {
        Vehicle vehicle = getVehicle(caseId, vehicleId);
        RegistrationNumber registration = parseRegistration(details.registrationNumber());
        if (registration != null
                && !registration.equals(vehicle.registrationNumber())
                && vehicleRepository.existsByCaseIdAndRegistration(vehicle.caseId(), registration)) {
            throw new ValidationException(
                    "Vehicle " + registration.value() + " is already recorded on this case");
        }
        vehicle.assignRegistration(registration);
        vehicle.markOffending(details.offending());
        bindPersons(vehicle, vehicle.caseId(), details);
        return vehicleRepository.save(vehicle);
    }

    private void bindPersons(Vehicle vehicle, Long caseId, VehicleDetails details) {
        if (details.driverPersonId() != null) {
            requirePersonInCase(details.driverPersonId(), caseId);
            vehicle.assignDriver(details.driverPersonId());
        } else {
            vehicle.assignDriver(null);
        }
        if (details.ownerPersonId() != null) {
            requirePersonInCase(details.ownerPersonId(), caseId);
            vehicle.assignOwner(details.ownerPersonId());
        } else {
            vehicle.assignOwner(null);
        }
    }

    private RegistrationNumber parseRegistration(String raw) {
        return raw == null || raw.isBlank() ? null : RegistrationNumber.of(raw);
    }

    private void requirePersonInCase(Long personId, Long caseId) {
        var person = personRepository
                .findById(personId)
                .orElseThrow(() -> ResourceNotFoundException.of("Person", personId));
        if (!person.caseId().equals(caseId)) {
            throw new ValidationException(
                    "Person " + personId + " does not belong to case " + caseId);
        }
    }

    private void requireCase(Long caseId) {
        caseAccessService.requireCase(caseId);
    }
}
