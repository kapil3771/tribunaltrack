package com.tribunaltrack.forms.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.CaseParticipant;
import com.tribunaltrack.caseregistry.domain.repository.CaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.forms.domain.model.FormCopy;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.vo.CopyStatus;
import com.tribunaltrack.forms.domain.repository.FormCopyRepository;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.CopyRecipientKind;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Statutory form copies: recipient routing kept separate from submission.
 *
 * <p>Authorization is deliberately narrow. Routing a copy requires record scope
 * on the submission's case (creator or oversight). Reading copies of a
 * submission requires case read scope or being a named recipient. Acknowledging
 * requires being the named recipient. A copy is never a submit/edit grant and
 * never confers access to another case.
 */
@Service
public class FormCopyService {

    private final FormSubmissionRepository submissions;
    private final FormCopyRepository copies;
    private final CaseAccessService caseAccess;
    private final CaseRepository cases;
    private final CaseParticipantRepository participants;
    private final UserRepository users;

    public FormCopyService(FormSubmissionRepository submissions, FormCopyRepository copies,
            CaseAccessService caseAccess, CaseRepository cases, CaseParticipantRepository participants,
            UserRepository users) {
        this.submissions = submissions;
        this.copies = copies;
        this.caseAccess = caseAccess;
        this.cases = cases;
        this.participants = participants;
        this.users = users;
    }

    /** Routes a copy of a submission to a recipient. Requires case record scope. */
    @Transactional
    public FormCopy route(Long submissionId, CopyRecipientKind kind, Long recipientUserId,
            String label) {
        FormSubmission submission = requireSubmission(submissionId);
        caseAccess.requireCaseForUpdate(submission.caseId());
        FormCopy candidate = kind == CopyRecipientKind.INTERNAL_USER
                ? FormCopy.internal(submissionId, submission.caseId(), recipientUserId, label)
                : FormCopy.external(submissionId, submission.caseId(), label);
        boolean duplicate = copies.findByFormSubmissionId(submissionId).stream()
                .anyMatch(existing -> existing.recipientKind() == kind
                        && java.util.Objects.equals(existing.recipientUserId(), recipientUserId)
                        && existing.recipientLabel().equals(candidate.recipientLabel()));
        if (duplicate) {
            throw new ValidationException("This copy recipient has already been recorded for the submission");
        }
        FormCopy saved = copies.save(candidate);
        if (kind == CopyRecipientKind.INTERNAL_USER) {
            // In-application delivery to a verified recipient account.
            return copies.save(saved.markDelivered(Instant.now()));
        }
        // No delivery channel exists for an external party: leave the copy PENDING.
        return saved;
    }

    /**
     * Creates copy records for a successful submission, following the documented
     * responsibility matrix. Internal recipients are assigned participants and are
     * marked delivered in-application; documented external recipients are recorded
     * as PENDING because the system cannot verify delivery. Existing rows are not
     * duplicated, so a retried call is a no-op for those recipients.
     */
    @Transactional
    public void routeForSubmission(Long submissionId) {
        FormSubmission submission = requireSubmission(submissionId);
        // Lock the parent case even when invoked by the submission listener or a
        // concurrent retry. This also covers nullable external-recipient keys in
        // V28's existing index without a destructive duplicate-cleanup migration.
        cases.findByIdForUpdate(submission.caseId())
                .orElseThrow(() -> ResourceNotFoundException.of("Case", submission.caseId()));
        List<StatutoryCopyMatrix.CopyTarget> targets =
                StatutoryCopyMatrix.forForm(submission.formNumber());
        if (targets.isEmpty()) {
            return;
        }
        List<CaseParticipant> activeParticipants = participants.findByCaseId(submission.caseId()).stream()
                .filter(caseAccess::isCurrentAssignment)
                .filter(p -> users.findById(p.userId())
                        .filter(user -> user.canAuthenticate()
                                && CaseAccessService.expectedRole(p.role()).equals(user.role().name().value()))
                        .isPresent())
                .toList();
        List<FormCopy> recorded = new ArrayList<>(copies.findByFormSubmissionId(submissionId));
        Instant now = Instant.now();

        for (StatutoryCopyMatrix.CopyTarget target : targets) {
            List<CaseParticipant> internal = target.internalRole() == null
                    ? List.of()
                    : activeParticipants.stream()
                            .filter(p -> p.role() == target.internalRole())
                            .toList();
            if (!internal.isEmpty()) {
                for (CaseParticipant participant : internal) {
                    if (alreadyRecorded(recorded, CopyRecipientKind.INTERNAL_USER,
                            participant.userId(), target.label())) {
                        continue;
                    }
                    FormCopy saved = copies.save(FormCopy.internal(submissionId, submission.caseId(),
                            participant.userId(), target.label()));
                    recorded.add(copies.save(saved.markDelivered(now)));
                }
            } else if (!alreadyRecorded(recorded, CopyRecipientKind.EXTERNAL_PARTY, null, target.label())) {
                recorded.add(copies.save(FormCopy.external(submissionId, submission.caseId(), target.label())));
            }
        }
    }

    private static boolean alreadyRecorded(List<FormCopy> recorded, CopyRecipientKind kind,
            Long recipientUserId, String label) {
        return recorded.stream().anyMatch(copy -> copy.recipientKind() == kind
                && java.util.Objects.equals(copy.recipientUserId(), recipientUserId)
                && copy.recipientLabel().equals(label));
    }

    /** Copies recorded against a submission: all for authorized case staff, else only the caller's own. */
    @Transactional(readOnly = true)
    public List<CopyView> listForSubmission(Long submissionId) {
        FormSubmission submission = requireSubmission(submissionId);
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null) {
            throw new AuthorizationException("Authentication is required");
        }
        if (caseAccess.canAccess(submission.caseId())) {
            return copies.findByFormSubmissionId(submissionId).stream()
                    .map(this::enrich)
                    .toList();
        }
        return copies.findByFormSubmissionId(submissionId).stream()
                .filter(copy -> principal.userId().equals(copy.recipientUserId()))
                .map(this::enrich)
                .toList();
    }

    /** Copies addressed to the authenticated recipient. */
    @Transactional(readOnly = true)
    public List<CopyView> listForRecipient() {
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null) {
            throw new AuthorizationException("Authentication is required");
        }
        return copies.findByRecipientUserId(principal.userId()).stream()
                .map(this::enrich)
                .toList();
    }

    /** Marks a copy received. Only the named recipient may acknowledge. */
    @Transactional
    public FormCopy acknowledge(Long copyId) {
        FormCopy copy = copies.findById(copyId)
                .orElseThrow(() -> ResourceNotFoundException.of("FormCopy", copyId));
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null
                || !principal.userId().equals(copy.recipientUserId())) {
            throw new AuthorizationException("Only the named recipient may acknowledge this copy");
        }
        if (copy.status() == CopyStatus.ACKNOWLEDGED) {
            return copy;
        }
        if (copy.status() != CopyStatus.DELIVERED) {
            throw new ValidationException("Only a delivered copy may be acknowledged");
        }
        return copies.save(copy.acknowledge(Instant.now()));
    }

    /**
     * Authorizes download of the rendered form behind a specific copy. The caller
     * must be the named internal recipient; no general case or form access is
     * required or granted. This grants access to that one copy only — it never
     * widens case scope, form-read scope or submission rights.
     */
    @Transactional(readOnly = true)
    public FormSubmission authorizeCopyDownload(Long copyId) {
        FormCopy copy = copies.findById(copyId)
                .orElseThrow(() -> ResourceNotFoundException.of("FormCopy", copyId));
        AuthenticatedPrincipal principal = currentPrincipal();
        if (principal == null || principal.userId() == null) {
            throw new AuthorizationException("Authentication is required");
        }
        if (copy.recipientKind() != CopyRecipientKind.INTERNAL_USER
                || !principal.userId().equals(copy.recipientUserId())) {
            throw new AuthorizationException("Only the named recipient may download this copy");
        }
        if (copy.status() != CopyStatus.DELIVERED && copy.status() != CopyStatus.ACKNOWLEDGED) {
            throw new ValidationException("This copy is not available for download; ask staff to review its delivery status");
        }
        FormSubmission submission = requireSubmission(copy.formSubmissionId());
        if (!copy.caseId().equals(submission.caseId())) {
            throw new ValidationException("This copy does not match its form's case; ask staff to review the discrepancy");
        }
        return submission;
    }

    private FormSubmission requireSubmission(Long submissionId) {
        return submissions.findById(submissionId)
                .orElseThrow(() -> ResourceNotFoundException.of("FormSubmission", submissionId));
    }

    private CopyView enrich(FormCopy copy) {
        var submission = submissions.findById(copy.formSubmissionId()).orElse(null);
        String formNumber = submission == null ? null : submission.formNumber().name();
        Long submittedBy = submission == null ? null : submission.submittedBy();
        String caseReference = cases.findById(copy.caseId())
                .map(caseEntity -> caseEntity.fir().firNumber())
                .orElse(null);
        return new CopyView(copy, formNumber, caseReference, submittedBy);
    }

    private static AuthenticatedPrincipal currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return authentication.getPrincipal() instanceof AuthenticatedPrincipal principal
                ? principal
                : null;
    }
}
