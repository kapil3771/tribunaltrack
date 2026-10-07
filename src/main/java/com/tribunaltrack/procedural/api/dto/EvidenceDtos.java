package com.tribunaltrack.procedural.api.dto;

import com.tribunaltrack.procedural.domain.model.EvidenceRecord;
import com.tribunaltrack.procedural.domain.model.ExaminationRecord;
import com.tribunaltrack.procedural.domain.vo.EvidenceType;
import com.tribunaltrack.procedural.domain.vo.ExaminationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Request/response payloads for the evidence and examination endpoints (PROC-005). */
public final class EvidenceDtos {

    private EvidenceDtos() {
    }

    public record RecordEvidenceRequest(
            Long hearingId,
            @NotNull EvidenceType evidenceType,
            @NotBlank @Size(max = 300) String title,
            @Size(max = 2000) String description,
            @Size(max = 60) String exhibitMark,
            @Size(max = 300) String source,
            Long referenceDocumentId,
            @NotNull LocalDate recordedOn) {
    }

    public record RecordExaminationRequest(
            Long hearingId,
            @NotNull ExaminationType examinationType,
            Long personId,
            @Size(max = 200) String witnessName,
            @NotBlank @Size(max = 4000) String summary,
            @NotNull LocalDate conductedOn) {
    }

    public record EvidenceResponse(
            Long id,
            Long caseId,
            Long hearingId,
            EvidenceType evidenceType,
            String title,
            String description,
            String exhibitMark,
            String source,
            Long referenceDocumentId,
            LocalDate recordedOn) {

        public static EvidenceResponse from(EvidenceRecord evidence) {
            return new EvidenceResponse(evidence.id(), evidence.caseId(), evidence.hearingId(),
                    evidence.evidenceType(), evidence.title(), evidence.description(),
                    evidence.exhibitMark(), evidence.source(), evidence.referenceDocumentId(),
                    evidence.recordedOn());
        }
    }

    public record ExaminationResponse(
            Long id,
            Long caseId,
            Long hearingId,
            ExaminationType examinationType,
            Long personId,
            String witnessName,
            String summary,
            LocalDate conductedOn) {

        public static ExaminationResponse from(ExaminationRecord examination) {
            return new ExaminationResponse(examination.id(), examination.caseId(),
                    examination.hearingId(), examination.examinationType(), examination.personId(),
                    examination.witnessName(), examination.summary(), examination.conductedOn());
        }
    }
}
