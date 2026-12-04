package com.tribunaltrack.documents.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.shared.exception.AuthorizationException;
import org.springframework.stereotype.Service;

/**
 * Record-scoped read authorization for documents (Patch E3). The case creator
 * and oversight roles ({@code ADMIN}, {@code TRIBUNAL_CLERK}) read every
 * document on their case; an assigned participant reads only documents whose
 * stored visibility permits it:
 *
 * <ul>
 *   <li>{@code OWNER_OVERSIGHT_ONLY} — participants are denied (legacy default);</li>
 *   <li>{@code ASSIGNED_CASE_PARTICIPANTS} — any active, role-matching participant
 *       on the case (the case-scope check already proved the assignment);</li>
 *   <li>{@code ASSIGNED_INSURER_POLICY} — only an insurer actively assigned to
 *       the document's exact policy. An SLSA representative or an insurer assigned
 *       to a different policy on the same case is denied.</li>
 * </ul>
 *
 * <p>Fail-closed: a policy-scoped document with a missing policy reference is
 * never readable by a participant. Reads and mutations stay separate — this
 * service is never used by upload/version/archive classification paths.
 */
@Service
public class DocumentAccessService {

    private final CaseAccessService caseAccess;

    public DocumentAccessService(CaseAccessService caseAccess) {
        this.caseAccess = caseAccess;
    }

    /** Read check addressed by a document id (403 unless authorized). */
    public void requireRead(DocumentDescriptor document) {
        Case caseEntity = caseAccess.requireCaseRead(document.caseId());
        if (!canRead(caseEntity, document)) {
            throw new AuthorizationException("You are not authorized to read document "
                    + document.id() + " on case " + document.caseId());
        }
    }

    /**
     * Whether the current principal may read the document, given the case has
     * already passed a read-scope check. Used to filter listing results without
     * leaking the existence of out-of-scope documents.
     */
    public boolean canRead(Case caseEntity, DocumentDescriptor document) {
        if (caseAccess.canAccess(caseEntity)) {
            return true;
        }
        return switch (document.visibility()) {
            case OWNER_OVERSIGHT_ONLY -> false;
            case ASSIGNED_CASE_PARTICIPANTS -> true;
            case ASSIGNED_INSURER_POLICY -> insurerAssignedToPolicy(document);
        };
    }

    private boolean insurerAssignedToPolicy(DocumentDescriptor document) {
        Long policyId = document.insurancePolicyId();
        if (policyId == null) {
            return false;
        }
        // A denied listing row is an expected predicate result. Throwing through
        // a joined transaction here marks the authorized list rollback-only.
        return caseAccess.insurerPolicyScope(document.caseId()).contains(policyId);
    }
}
