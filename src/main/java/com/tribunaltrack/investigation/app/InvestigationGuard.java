package com.tribunaltrack.investigation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.VehicleRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/**
 * Shared investigation invariants. Case access is delegated to the shared
 * {@link CaseAccessService} (creator or authorized oversight role) so every
 * case-specific investigation read/write is record-scoped (TT-CRIT-002).
 */
final class InvestigationGuard {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).build();
    private InvestigationGuard() {}

    /** Requires the case to exist and the caller to have record-scoped access to it. */
    static void requireCase(CaseAccessService caseAccess, Long caseId) {
        caseAccess.requireCase(caseId);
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

    /** These existing API fields contain serialized JSON, not unescaped free text. */
    static void requireJson(String value, String field) {
        if (value == null) return;
        try {
            if (value.isBlank() || JSON.readTree(value) == null)
                throw new ValidationException("Findings must be valid JSON", Map.of(field, "Enter valid JSON or leave unrecorded"));
        } catch (JacksonException ex) {
            throw new ValidationException("Findings must be valid JSON", Map.of(field, "Enter valid JSON or leave unrecorded"));
        }
    }
}
