package com.tribunaltrack.retention.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.retention.api.dto.LegalHoldResponse;
import com.tribunaltrack.retention.api.dto.PlaceLegalHoldRequest;
import com.tribunaltrack.retention.api.dto.ReleaseLegalHoldRequest;
import com.tribunaltrack.retention.api.dto.RetentionPolicyResponse;
import com.tribunaltrack.retention.app.RetentionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative retention surface (SEC-004). Restricted to the
 * {@code RETENTION_MANAGE} authority (ADMIN). It exposes the active policy and
 * the legal-hold register; it never performs destructive retention, which stays
 * gated behind an approved configuration and the execution port.
 */
@RestController
@RequestMapping("/api/v1/admin/retention")
@Tag(name = "Retention & Legal Holds", description = "Retention policy status and legal-hold administration")
public class RetentionAdminController {

    private final RetentionService retention;

    public RetentionAdminController(RetentionService retention) {
        this.retention = retention;
    }

    @GetMapping("/policy")
    @PreAuthorize("hasAuthority('RETENTION_MANAGE')")
    @Operation(summary = "Show the active retention policy (disabled until legally approved)")
    public RetentionPolicyResponse policy() {
        return RetentionPolicyResponse.from(retention.policy());
    }

    @GetMapping("/legal-holds")
    @PreAuthorize("hasAuthority('RETENTION_MANAGE')")
    @Operation(summary = "List legal holds for a subject")
    public List<LegalHoldResponse> holds(@RequestParam String subjectType, @RequestParam String subjectId) {
        return retention.holdsForSubject(subjectType, subjectId).stream().map(LegalHoldResponse::from).toList();
    }

    @PostMapping("/legal-holds")
    @PreAuthorize("hasAuthority('RETENTION_MANAGE')")
    @Operation(summary = "Place a legal hold on a subject")
    public ResponseEntity<LegalHoldResponse> place(@Valid @RequestBody PlaceLegalHoldRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        LegalHoldResponse body = LegalHoldResponse.from(retention.placeHold(request.subjectType(),
                request.subjectId(), request.reason(), principal == null ? null : principal.userId()));
        return ResponseEntity.created(URI.create("/api/v1/admin/retention/legal-holds/" + body.id())).body(body);
    }

    @PostMapping("/legal-holds/{id}/release")
    @PreAuthorize("hasAuthority('RETENTION_MANAGE')")
    @Operation(summary = "Release a legal hold")
    public LegalHoldResponse release(@PathVariable Long id, @Valid @RequestBody ReleaseLegalHoldRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return LegalHoldResponse.from(retention.releaseHold(id, request.reason(),
                principal == null ? null : principal.userId()));
    }
}
