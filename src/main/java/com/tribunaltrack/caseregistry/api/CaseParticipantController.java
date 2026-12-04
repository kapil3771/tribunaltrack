package com.tribunaltrack.caseregistry.api;

import com.tribunaltrack.caseregistry.api.dto.CreateParticipantRequest;
import com.tribunaltrack.caseregistry.api.dto.ParticipantResponse;
import com.tribunaltrack.caseregistry.app.CaseParticipantService;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Case-participant assignment endpoints (Patch E0 access-control policy).
 * Assignment management requires a case-scoped IO or Tribunal registry
 * ({@code PARTICIPANT_ASSIGN}: IO, TRIBUNAL_CLERK and ADMIN); participants cannot
 * assign themselves or others.
 */
@RestController
@RequestMapping("/api/v1/cases/{caseId}/participants")
public class CaseParticipantController {

    private final CaseParticipantService participantService;

    public CaseParticipantController(CaseParticipantService participantService) {
        this.participantService = participantService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('CASE_READ')")
    public List<ParticipantResponse> list(@PathVariable Long caseId) {
        return participantService.list(caseId).stream().map(ParticipantResponse::from).toList();
    }

    @GetMapping("/assignable-accounts")
    @PreAuthorize("hasAuthority('PARTICIPANT_ASSIGN')")
    public List<CaseParticipantService.AssignableAccount> assignableAccounts(@PathVariable Long caseId) {
        return participantService.assignableAccounts(caseId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PARTICIPANT_ASSIGN')")
    public ResponseEntity<ParticipantResponse> assign(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateParticipantRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        CaseParticipant assigned = participantService.assign(
                caseId,
                request.userId(),
                ParticipantRole.from(request.participantRole()),
                request.insurancePolicyId(),
                request.personId(),
                principal.userId());
        return ResponseEntity.created(URI.create(
                        "/api/v1/cases/" + caseId + "/participants/" + assigned.id()))
                .body(ParticipantResponse.from(assigned));
    }

    @DeleteMapping("/{participantId}")
    @PreAuthorize("hasAuthority('PARTICIPANT_ASSIGN')")
    public ParticipantResponse revoke(
            @PathVariable Long caseId,
            @PathVariable Long participantId,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ParticipantResponse.from(
                participantService.revoke(caseId, participantId, principal.userId()));
    }
}
