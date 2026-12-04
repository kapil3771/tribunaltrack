package com.tribunaltrack.desktop.api.cases.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Case-registration payload mirroring the backend
 * {@code caseregistry.api.dto.CreateCaseRequest} (Blueprint §5 Cases POST). Field names and
 * optionality are the frozen contract — do not add fields the backend does not accept.
 *
 * <p>Required by the backend: {@code firNumber}, {@code policeStation} (both non-blank) and
 * {@code accidentDate}. Everything else is optional and omitted when null. Date/time
 * components are serialized as ISO-8601 strings (the shared client mapper otherwise writes
 * {@code java.time} values as arrays).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CreateCaseRequest(
        String firNumber,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate firDate,
        String policeStation,
        String section,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalDate accidentDate,
        @JsonFormat(shape = JsonFormat.Shape.STRING) LocalTime accidentTime,
        String accidentPlace,
        String natureOfAccident) {
}
