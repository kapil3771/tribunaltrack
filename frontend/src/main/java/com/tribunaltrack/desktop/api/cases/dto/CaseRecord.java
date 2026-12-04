package com.tribunaltrack.desktop.api.cases.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Case projection returned by {@code GET /api/v1/cases} and
 * {@code GET /api/v1/cases/{id}}. Field names mirror the backend
 * {@code caseregistry.api.dto.CaseResponse} record exactly — do not add fields the
 * backend does not send.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CaseRecord(
        Long id,
        String firNumber,
        LocalDate firDate,
        String policeStation,
        String section,
        LocalDate accidentDate,
        LocalTime accidentTime,
        String accidentPlace,
        String natureOfAccident,
        String status) {
}
