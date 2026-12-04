package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Case amendment payload (Blueprint §5 Cases PUT). Amends the mutable accident
 * particulars and the statutory section; the FIR natural key is immutable.
 */
public record UpdateCaseRequest(
        String section,
        @NotNull(message = "accidentDate is required") LocalDate accidentDate,
        LocalTime accidentTime,
        String accidentPlace,
        String natureOfAccident) {
}
