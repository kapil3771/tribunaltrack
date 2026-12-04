package com.tribunaltrack.forms.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.model.FormSubmission;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.FormLockedException;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;
import com.tribunaltrack.workflow.api.SubmissionGateApi;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class FormSubmissionService {
    private final CaseAccessService caseAccess;
    private final FormSubmissionRepository submissions;
    private final FormValidationService validation;
    private final FormProjectionService projection;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher events;
    private final SubmissionGateApi workflowGate;
    private final FormSubmitterPolicy submitterPolicy;

    @Autowired
    public FormSubmissionService(CaseAccessService caseAccess, FormSubmissionRepository submissions,
            FormValidationService validation, FormProjectionService projection,
            ObjectMapper objectMapper, ApplicationEventPublisher events, SubmissionGateApi workflowGate,
            FormSubmitterPolicy submitterPolicy) {
        this.caseAccess = caseAccess;
        this.submissions = submissions;
        this.validation = validation;
        this.projection = projection;
        this.objectMapper = objectMapper;
        this.events = events;
        this.workflowGate = workflowGate;
        this.submitterPolicy = submitterPolicy;
    }

    @Transactional
    public FormSubmission submit(Long caseId, FormNumber number, Map<String, Object> payload,
            Long submittedBy) {
        return submit(caseId, number, payload, submittedBy, null);
    }

    /**
     * Submits a form. Form XI additionally requires the caller to be an insurer
     * explicitly assigned to {@code insurancePolicyId} on the case; Form XII
     * requires an explicit case-level SLSA assignment; Forms III/IV require an
     * OWNER assignment and Forms VI/VIA a CLAIMANT assignment. All other forms
     * retain creator/oversight record scope. Participant links never grant
     * authority for a form the caller's role may not submit ({@link FormSubmitterPolicy}).
     */
    @Transactional
    public FormSubmission submit(Long caseId, FormNumber number, Map<String, Object> payload,
            Long submittedBy, Long insurancePolicyId) {
        caseAccess.lockCaseForSubmission(caseId);
        requireSubmissionAccess(caseId, number, insurancePolicyId);
        submitterPolicy.requireAuthority(number);
        if (number == FormNumber.XI && payload != null && payload.containsKey("captureVersion")
                && (!(payload.get("insurancePolicyId") instanceof Number policy)
                        || !policy.toString().equals(String.valueOf(insurancePolicyId)))) {
            throw new ValidationException("The guided decision must match the assigned submission policy");
        }
        workflowGate.validate(caseId, number);
        if (submissions.existsByCaseIdAndFormNumber(caseId, number)) {
            throw new FormLockedException("Form " + number + " has already been submitted for case " + caseId);
        }
        Map<String, Object> capturedPayload = payload == null ? null : new java.util.LinkedHashMap<>(payload);
        validation.validate(caseId, number, capturedPayload);
        Long policyScope = number == FormNumber.XI ? insurancePolicyId : null;
        FormSubmission saved = submissions.save(FormSubmission.submit(
                caseId, number, serialize(capturedPayload), submittedBy, Instant.now(), policyScope));
        projection.project(saved.id(), capturedPayload);
        events.publishEvent(new FormSubmittedEvent(saved.id(), caseId, number));
        return saved;
    }

    /** Expected denials/gate failures must not roll back the enclosing read projection. No locks or writes. */
    @Transactional(readOnly = true, propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void validateSubmissionPrerequisites(Long caseId, FormNumber number, Long insurancePolicyId) {
        requireSubmissionAccess(caseId, number, insurancePolicyId);
        submitterPolicy.requireAuthority(number);
        if (submissions.existsByCaseIdAndFormNumber(caseId, number))
            throw new FormLockedException("Form " + number + " is already recorded at case scope; submissions remain immutable");
        workflowGate.validate(caseId, number);
    }

    private void requireSubmissionAccess(Long caseId, FormNumber number, Long insurancePolicyId) {
        if (number == FormNumber.XI) {
            caseAccess.requireInsurerAssignment(caseId, insurancePolicyId);
        } else if (number == FormNumber.XII) {
            caseAccess.requireSlsaAssignment(caseId);
        } else if (number == FormNumber.III || number == FormNumber.IV) {
            caseAccess.requireOwnerAssignment(caseId);
        } else if (number == FormNumber.VI || number == FormNumber.VIA) {
            caseAccess.requireClaimantAssignment(caseId);
        } else {
            caseAccess.requireCase(caseId);
        }
    }

    /**
     * Loads a submission addressed by its global id, then authorizes against the
     * submission's actual owning case (never a caller-supplied case id). A
     * foreign submission is denied by {@link CaseAccessService}; an unknown id
     * remains a 404.
     */
    @Transactional(readOnly = true)
    public FormSubmission get(Long submissionId) {
        FormSubmission submission = submissions.findById(submissionId)
                .orElseThrow(() -> ResourceNotFoundException.of("FormSubmission", submissionId));
        requireFormRead(submission);
        return submission;
    }

    /** Immutable submitted content, authorized exactly like metadata/PDF reads. */
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public Map<String, Object> content(Long submissionId) {
        FormSubmission submission = get(submissionId);
        return objectMapper.readValue(submission.payloadJson(), Map.class);
    }

    @Transactional(readOnly = true)
    public List<FormSubmission> list(Long caseId) {
        Case caseEntity = caseAccess.requireCaseRead(caseId);
        List<FormSubmission> all = submissions.findByCaseId(caseId);
        if (caseAccess.canAccess(caseEntity)) {
            return all;
        }
        AuthenticatedPrincipal principal = FormSubmitterPolicy.currentPrincipal();
        if (principal == null) {
            throw new AuthorizationException("Authentication is required to view forms");
        }
        Set<Long> policyScope = caseAccess.insurerPolicyScope(caseId);
        return all.stream()
                .filter(form -> submitterPolicy.authorizedRoles(form.formNumber())
                        .contains(principal.roleName()))
                .filter(form -> !isStakeholder(principal) || principal.userId().equals(form.submittedBy()))
                .filter(form -> form.formNumber() != FormNumber.XI
                        || (form.insurancePolicyId() != null
                                && policyScope.contains(form.insurancePolicyId())))
                .toList();
    }

    /**
     * Read access to a form: creator/oversight read the whole case; an assigned
     * participant may read only the forms their statutory role authors (reusing
     * {@link FormSubmitterPolicy}) and, for Form XI, only when the submission's
     * stored policy is one the insurer is actively assigned to. A legacy Form XI
     * with no policy is invisible to participants. Out-of-scope Form XI reads are
     * reported as not-found so the existence of another insurer's submission is
     * not disclosed.
     */
    private void requireFormRead(FormSubmission submission) {
        Long caseId = submission.caseId();
        Case caseEntity = caseAccess.requireCaseRead(caseId);
        if (caseAccess.canAccess(caseEntity)) {
            return;
        }
        AuthenticatedPrincipal principal = FormSubmitterPolicy.currentPrincipal();
        if (principal == null
                || !submitterPolicy.authorizedRoles(submission.formNumber()).contains(principal.roleName())) {
            throw new AuthorizationException(
                    "You are not authorized to view form " + submission.formNumber() + " on case " + caseId);
        }
        if (isStakeholder(principal) && !principal.userId().equals(submission.submittedBy())) {
            throw new AuthorizationException("You are not authorized to view another stakeholder's submission");
        }
        if (submission.formNumber() == FormNumber.XI
                && (submission.insurancePolicyId() == null
                        || !caseAccess.insurerPolicyScope(caseId).contains(submission.insurancePolicyId()))) {
            throw ResourceNotFoundException.of("FormSubmission", submission.id());
        }
    }

    private static boolean isStakeholder(AuthenticatedPrincipal principal) {
        return "OWNER".equals(principal.roleName()) || "CLAIMANT".equals(principal.roleName());
    }

    private String serialize(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception exception) {
            throw new ValidationException("Form payload could not be serialized");
        }
    }
}
