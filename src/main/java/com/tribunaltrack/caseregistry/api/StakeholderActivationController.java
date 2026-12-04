package com.tribunaltrack.caseregistry.api;

import com.tribunaltrack.caseregistry.api.dto.ActivateStakeholderRequest;
import com.tribunaltrack.caseregistry.api.dto.ActivationIssuedResponse;
import com.tribunaltrack.caseregistry.api.dto.ActivationResultResponse;
import com.tribunaltrack.caseregistry.api.dto.InitiateActivationRequest;
import com.tribunaltrack.caseregistry.app.StakeholderActivationService;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Stakeholder activation endpoints.
 *
 * <p>Issuing a code requires {@code PARTICIPANT_ASSIGN} and record scope on the
 * case (enforced in the service). Activation itself is intentionally public: the
 * single-use code is the credential, bound to a pre-registered stakeholder record
 * and an expiry.
 */
@RestController
@RequestMapping("/api/v1")
public class StakeholderActivationController {

    private final StakeholderActivationService activations;

    public StakeholderActivationController(StakeholderActivationService activations) {
        this.activations = activations;
    }

    @PostMapping("/cases/{caseId}/stakeholder-activations")
    @PreAuthorize("hasAuthority('PARTICIPANT_ASSIGN')")
    public ActivationIssuedResponse initiate(@PathVariable Long caseId,
            @Valid @RequestBody InitiateActivationRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ActivationIssuedResponse.from(activations.initiate(
                caseId, request.personId(), request.username(), principal.userId()));
    }

    @PostMapping("/stakeholder-activations/activate")
    public ActivationResultResponse activate(@Valid @RequestBody ActivateStakeholderRequest request) {
        return ActivationResultResponse.from(activations.activate(request.code(), request.password()));
    }
}
