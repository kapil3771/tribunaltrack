package com.tribunaltrack.caseregistry.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Case registration payload (Blueprint §5 Cases POST). FIR number + police station
 * form the natural key and are mandatory; accident date anchors statutory
 * deadlines and is mandatory. Nature is a {@code NatureOfAccident} name.
 */
public record CreateCaseRequest(
        @NotBlank(message = "firNumber is required") String firNumber,
        LocalDate firDate,
        @NotBlank(message = "policeStation is required") String policeStation,
        String section,
        @NotNull(message = "accidentDate is required") LocalDate accidentDate,
        LocalTime accidentTime,
        String accidentPlace,
        String natureOfAccident) {
}
