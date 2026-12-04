package com.tribunaltrack.procedural.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.procedural.api.dto.EvidenceDtos.EvidenceResponse;
import com.tribunaltrack.procedural.api.dto.EvidenceDtos.ExaminationResponse;
import com.tribunaltrack.procedural.api.dto.EvidenceDtos.RecordEvidenceRequest;
import com.tribunaltrack.procedural.api.dto.EvidenceDtos.RecordExaminationRequest;
import com.tribunaltrack.procedural.app.EvidenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Evidence and examination endpoints (PROC-005). */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Procedural — Evidence", description = "Record evidence and IEA s.165 examinations")
public class EvidenceController {

    private final EvidenceService evidence;

    public EvidenceController(EvidenceService evidence) {
        this.evidence = evidence;
    }

    @PostMapping("/cases/{caseId}/evidence")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EVIDENCE_MANAGE')")
    @Operation(summary = "Record evidence on the case file")
    public EvidenceResponse recordEvidence(
            @PathVariable Long caseId,
            @Valid @RequestBody RecordEvidenceRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return EvidenceResponse.from(evidence.recordEvidence(
                caseId, request.hearingId(), request.evidenceType(), request.title(),
                request.description(), request.exhibitMark(), request.source(),
                request.referenceDocumentId(), request.recordedOn(), actor(principal)));
    }

    @GetMapping("/cases/{caseId}/evidence")
    @PreAuthorize("hasAuthority('EVIDENCE_READ')")
    @Operation(summary = "List evidence records for a case")
    public List<EvidenceResponse> listEvidence(@PathVariable Long caseId) {
        return evidence.listEvidenceByCase(caseId).stream().map(EvidenceResponse::from).toList();
    }

    @GetMapping("/evidence/{evidenceId}")
    @PreAuthorize("hasAuthority('EVIDENCE_READ')")
    @Operation(summary = "Get an evidence record")
    public EvidenceResponse getEvidence(@PathVariable Long evidenceId) {
        return EvidenceResponse.from(evidence.getEvidence(evidenceId));
    }

    @PostMapping("/cases/{caseId}/examinations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EVIDENCE_MANAGE')")
    @Operation(summary = "Record an examination of a party or witness")
    public ExaminationResponse recordExamination(
            @PathVariable Long caseId,
            @Valid @RequestBody RecordExaminationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ExaminationResponse.from(evidence.recordExamination(
                caseId, request.hearingId(), request.examinationType(), request.personId(),
                request.witnessName(), request.summary(), request.conductedOn(), actor(principal)));
    }

    @GetMapping("/cases/{caseId}/examinations")
    @PreAuthorize("hasAuthority('EVIDENCE_READ')")
    @Operation(summary = "List examination records for a case")
    public List<ExaminationResponse> listExaminations(@PathVariable Long caseId) {
        return evidence.listExaminationsByCase(caseId).stream().map(ExaminationResponse::from).toList();
    }

    @GetMapping("/examinations/{examinationId}")
    @PreAuthorize("hasAuthority('EVIDENCE_READ')")
    @Operation(summary = "Get an examination record")
    public ExaminationResponse getExamination(@PathVariable Long examinationId) {
        return ExaminationResponse.from(evidence.getExamination(examinationId));
    }

    private static Long actor(AuthenticatedPrincipal principal) {
        return principal == null ? null : principal.userId();
    }
}
