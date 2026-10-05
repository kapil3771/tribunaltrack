package com.tribunaltrack.postaward.api;

import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.postaward.api.dto.CancelObligationRequest;
import com.tribunaltrack.postaward.api.dto.CompleteObligationRequest;
import com.tribunaltrack.postaward.api.dto.CreateObligationRequest;
import com.tribunaltrack.postaward.api.dto.ObligationResponse;
import com.tribunaltrack.postaward.api.dto.SubmitObligationRequest;
import com.tribunaltrack.postaward.app.PostAwardObligationService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Post-award obligation endpoints. RBAC is enforced here; record-scope
 * (case/award ownership) is enforced in {@link PostAwardObligationService}.
 */
@RestController
@RequestMapping("/api/v1")
public class PostAwardObligationController {

    private final PostAwardObligationService obligations;

    public PostAwardObligationController(PostAwardObligationService obligations) {
        this.obligations = obligations;
    }

    @PostMapping("/cases/{caseId}/post-award-obligations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_MANAGE')")
    public ObligationResponse create(
            @PathVariable Long caseId,
            @Valid @RequestBody CreateObligationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ObligationResponse.from(obligations.create(
                caseId,
                request.awardId(),
                request.category(),
                request.recipient(),
                request.dueDate(),
                request.dueDateSource(),
                principal == null ? null : principal.userId()));
    }

    @GetMapping("/cases/{caseId}/post-award-obligations")
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_READ')")
    public List<ObligationResponse> listByCase(@PathVariable Long caseId) {
        return obligations.listByCase(caseId).stream().map(ObligationResponse::from).toList();
    }

    @GetMapping("/awards/{awardId}/post-award-obligations")
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_READ')")
    public List<ObligationResponse> listByAward(@PathVariable Long awardId) {
        return obligations.listByAward(awardId).stream().map(ObligationResponse::from).toList();
    }

    @GetMapping("/post-award-obligations/{obligationId}")
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_READ')")
    public ObligationResponse get(@PathVariable Long obligationId) {
        return ObligationResponse.from(obligations.get(obligationId));
    }

    @PatchMapping("/post-award-obligations/{obligationId}/submit")
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_MANAGE')")
    public ObligationResponse submit(
            @PathVariable Long obligationId,
            @Valid @RequestBody SubmitObligationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ObligationResponse.from(obligations.markSubmitted(
                obligationId,
                request.submittedAt(),
                request.evidenceReference(),
                principal == null ? null : principal.userId()));
    }

    @PatchMapping("/post-award-obligations/{obligationId}/complete")
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_MANAGE')")
    public ObligationResponse complete(
            @PathVariable Long obligationId,
            @Valid @RequestBody CompleteObligationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ObligationResponse.from(obligations.markCompleted(
                obligationId,
                request.completedAt(),
                request.evidenceReference(),
                request.outcome(),
                principal == null ? null : principal.userId()));
    }

    @PatchMapping("/post-award-obligations/{obligationId}/cancel")
    @PreAuthorize("hasAuthority('POST_AWARD_OBLIGATION_MANAGE')")
    public ObligationResponse cancel(
            @PathVariable Long obligationId,
            @Valid @RequestBody CancelObligationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ObligationResponse.from(obligations.cancel(
                obligationId, request.reason(), principal == null ? null : principal.userId()));
    }
}
