package com.tribunaltrack.caseregistry.api.dto;

import com.tribunaltrack.caseregistry.domain.model.Case;
import java.time.LocalDate;
import java.time.LocalTime;

/** Case projection returned to clients (Blueprint §5 Cases GET). */
public record CaseResponse(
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

    public static CaseResponse from(Case caseEntity) {
        return new CaseResponse(
                caseEntity.id(),
                caseEntity.fir().firNumber(),
                caseEntity.fir().firDate(),
                caseEntity.fir().policeStation(),
                caseEntity.fir().section(),
                caseEntity.accidentDate(),
                caseEntity.accidentTime(),
                caseEntity.accidentPlace(),
                caseEntity.natureOfAccident() == null ? null : caseEntity.natureOfAccident().name(),
                caseEntity.status().name());
    }
}
