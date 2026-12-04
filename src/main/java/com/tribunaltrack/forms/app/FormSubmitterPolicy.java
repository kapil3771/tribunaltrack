package com.tribunaltrack.forms.app;

import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.shared.exception.AuthorizationException;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Per-form statutory submitter authority (Blueprint §9 "only the statutory
 * submitter role may submit a given form number"; §15 item 5). A general
 * {@code FORM_SUBMIT} permission is necessary but not sufficient — the caller's
 * role must also appear in the mapping below. Enforced at the application
 * boundary so it cannot be bypassed by calling the service directly.
 *
 * <p>Mapping follows the submitted-by responsibility in the verified
 * responsibility matrix and the agreed product decisions:
 * <ul>
 *   <li>Forms I, II, V (IAR), VII, VIII, IX, X: IO — police author; Form IX is
 *       MVI "via IO". Form V stays on the IO workflow; the PDF-vs-documentation
 *       submitter conflict remains an explicit, unresolved ambiguity.</li>
 *   <li>Forms III, IV: OWNER (driver's/owner's forms submitted by the owner).</li>
 *   <li>Form VI, VIA: CLAIMANT (victim/claimant; the medical officer is a
 *       co-signatory, not a separate platform role).</li>
 *   <li>Form XI: INSURANCE_OFFICER (insurer's Designated Officer).</li>
 *   <li>Form XII: SLSA_REP (State Legal Services Authority).</li>
 *   <li>Forms XIII/XIV: written submissions by the parties → INSURANCE_OFFICER
 *       (respondent) and TRIBUNAL_CLERK (registry receiving the filing). The
 *       filer is ambiguous in source; flagged as unresolved.</li>
 *   <li>Forms XV–XVIII: TRIBUNAL_CLERK (Claims Tribunal).</li>
 *   <li>Form XX: IO (Stage I) and TRIBUNAL_CLERK (Claims Tribunal, Stage II); the
 *       Magistrate Court supplies the criminal-case details and is not mapped
 *       to the IO.</li>
 *   <li>Form XIX: no submitter is documented ("—", scheme description) — <b>fail
 *       closed</b>: no role may submit it.</li>
 * </ul>
 *
 * <p>{@code ADMIN} is deliberately not mapped to any form: the Blueprint ties
 * submission to the statutory submitter role, so a general administrator
 * permission does not override it.
 */
@Component
public class FormSubmitterPolicy {

    private static final String IO = "IO";
    private static final String TRIBUNAL_CLERK = "TRIBUNAL_CLERK";
    private static final String INSURANCE_OFFICER = "INSURANCE_OFFICER";
    private static final String SLSA_REP = "SLSA_REP";
    private static final String OWNER = "OWNER";
    private static final String CLAIMANT = "CLAIMANT";

    private static final Map<FormNumber, Set<String>> AUTHORIZED = Map.ofEntries(
            Map.entry(FormNumber.I, Set.of(IO)),
            Map.entry(FormNumber.II, Set.of(IO)),
            Map.entry(FormNumber.III, Set.of(OWNER)),
            Map.entry(FormNumber.IV, Set.of(OWNER)),
            Map.entry(FormNumber.V, Set.of(IO)),
            Map.entry(FormNumber.VI, Set.of(CLAIMANT)),
            Map.entry(FormNumber.VIA, Set.of(CLAIMANT)),
            Map.entry(FormNumber.VII, Set.of(IO)),
            Map.entry(FormNumber.VIII, Set.of(IO)),
            Map.entry(FormNumber.IX, Set.of(IO)),
            Map.entry(FormNumber.X, Set.of(IO)),
            Map.entry(FormNumber.XI, Set.of(INSURANCE_OFFICER)),
            Map.entry(FormNumber.XII, Set.of(SLSA_REP)),
            Map.entry(FormNumber.XIII, Set.of(TRIBUNAL_CLERK, INSURANCE_OFFICER)),
            Map.entry(FormNumber.XIV, Set.of(TRIBUNAL_CLERK, INSURANCE_OFFICER)),
            Map.entry(FormNumber.XV, Set.of(TRIBUNAL_CLERK)),
            Map.entry(FormNumber.XVI, Set.of(TRIBUNAL_CLERK)),
            Map.entry(FormNumber.XVII, Set.of(TRIBUNAL_CLERK)),
            Map.entry(FormNumber.XVIII, Set.of(TRIBUNAL_CLERK)),
            Map.entry(FormNumber.XX, Set.of(IO, TRIBUNAL_CLERK)));
    // FormNumber.XIX intentionally absent — fail closed.

    /** Roles authorized to submit the given form (empty means no role may). */
    public Set<String> authorizedRoles(FormNumber number) {
        return AUTHORIZED.getOrDefault(number, Set.of());
    }

    /** Requires the authenticated principal's role to be authorized for the form. */
    public void requireAuthority(FormNumber number) {
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null) {
            throw new AuthorizationException("Authentication is required to submit a statutory form");
        }
        if (!authorizedRoles(number).contains(principal.roleName())) {
            throw new AuthorizationException(
                    "Role " + principal.roleName() + " is not authorized to submit statutory Form " + number);
        }
    }

    static AuthenticatedPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return authentication.getPrincipal() instanceof AuthenticatedPrincipal principal
                ? principal
                : null;
    }
}
