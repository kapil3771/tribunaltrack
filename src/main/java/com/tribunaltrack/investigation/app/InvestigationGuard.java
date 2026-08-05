package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;

final class InvestigationGuard {
    private InvestigationGuard() {}
    static void requireCase(CaseRepository repository, Long caseId) {
        if (repository.findById(caseId).isEmpty()) throw ResourceNotFoundException.of("Case", caseId);
    }
    static void requireVehicle(VehicleRepository repository, Long vehicleId, Long caseId) {
        var value = repository.findById(vehicleId)
                .orElseThrow(() -> ResourceNotFoundException.of("Vehicle", vehicleId));
        if (!value.caseId().equals(caseId)) throw new ValidationException("Vehicle does not belong to case " + caseId);
    }
    static void requirePerson(PersonRepository repository, Long personId, Long caseId) {
        var value = repository.findById(personId)
                .orElseThrow(() -> ResourceNotFoundException.of("Person", personId));
        if (!value.caseId().equals(caseId)) throw new ValidationException("Person does not belong to case " + caseId);
    }
    static void requireConditional(Boolean condition, String detail, String message) {
        if (Boolean.TRUE.equals(condition) && (detail == null || detail.isBlank()))
            throw new ValidationException(message);
    }
}
