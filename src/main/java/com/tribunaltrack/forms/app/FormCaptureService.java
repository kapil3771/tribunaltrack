package com.tribunaltrack.forms.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.*;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.forms.domain.repository.FormSubmissionRepository;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.shared.exception.ValidationException;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Minimal typed injury capture, with current case/claimant/policy/document scope enforced on the server. */
@Service
public class FormCaptureService {
    public record Option(Long id, String label) {}
    public record Context(String natureOfAccident, Map<String, Object> caseFields, List<Option> claimants,
            List<Option> vehicles, List<Option> policies, List<Option> documents, List<String> submittedForms) {}
    private final CaseAccessService access;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholders;
    private final VehicleRepository vehicles;
    private final InsurancePolicyRepository policies;
    private final DocumentRetrievalService documents;
    private final FormSubmissionRepository forms;
    private final com.tribunaltrack.documents.domain.repository.DocumentVersionRepository versions;

    public FormCaptureService(CaseAccessService access, PersonRepository persons,
            CaseStakeholderRepository stakeholders, VehicleRepository vehicles,
            InsurancePolicyRepository policies, DocumentRetrievalService documents,
            FormSubmissionRepository forms, com.tribunaltrack.documents.domain.repository.DocumentVersionRepository versions) {
        this.access = access; this.persons = persons; this.stakeholders = stakeholders;
        this.vehicles = vehicles; this.policies = policies; this.documents = documents; this.forms = forms;
        this.versions = versions;
    }

    @Transactional(readOnly = true)
    public Context context(Long caseId) {
        var entity = access.requireCaseRead(caseId);
        var principal = FormSubmitterPolicy.currentPrincipal();
        boolean staff = access.canAccess(entity);
        Long ownClaimant = !staff && "CLAIMANT".equals(principal.roleName())
                ? access.requireClaimantAssignment(caseId).personId() : null;
        Set<Long> insurerScope = access.insurerPolicyScope(caseId);
        var roles = stakeholders.findByCaseId(caseId);
        List<Option> claimantChoices = persons.findByCaseId(caseId).stream()
                .filter(p -> staff || Set.of("SLSA_REP", "INSURANCE_OFFICER").contains(principal.roleName())
                        || ownClaimant != null && ownClaimant.equals(p.id()))
                .filter(p -> roles.stream().anyMatch(s -> p.id().equals(s.personId())
                        && (s.role() == StakeholderRole.CLAIMANT || s.role() == StakeholderRole.VICTIM)))
                .map(p -> new Option(p.id(), p.name().value())).toList();
        Map<String, Object> caseFields = new LinkedHashMap<>();
        caseFields.put("firNumber", entity.fir().firNumber());
        caseFields.put("policeStation", entity.fir().policeStation());
        caseFields.put("accidentDate", entity.accidentDate().toString());
        caseFields.put("accidentPlace", entity.accidentPlace());
        caseFields.put("caseStatus", entity.status().name());
        // Already-submitted numbers reveal prerequisite availability only, never other authors' content.
        return new Context(entity.natureOfAccident().name(), caseFields, claimantChoices,
                vehicles.findByCaseId(caseId).stream().map(v -> new Option(v.id(), v.registrationNumber().value())).toList(),
                policies.findByCaseId(caseId).stream()
                        .filter(p -> staff || !"INSURANCE_OFFICER".equals(principal.roleName()) || insurerScope.contains(p.id()))
                        .map(p -> new Option(p.id(), p.policyNumber() + " — " + p.insurerName())).toList(),
                documents.list(caseId).stream().filter(d -> d.status() == DocumentStatus.AVAILABLE && d.latestVersionNumber() > 0)
                        .map(d -> new Option(d.id(), d.category() + " — " + d.title())).toList(),
                forms.findByCaseId(caseId).stream().map(f -> f.formNumber().name()).toList());
    }

    /** Applies only to the versioned typed UI path. Existing free-form submission contracts stay intact. */
    public void validate(Long caseId, FormNumber number, Map<String, Object> payload) {
        if (!payload.containsKey("captureVersion")) return;
        if (!"injury-v1".equals(payload.get("captureVersion")))
            throw new ValidationException("Unsupported guided form version");
        if (!EnumSet.of(FormNumber.I, FormNumber.II, FormNumber.III, FormNumber.IV, FormNumber.V,
                FormNumber.VI, FormNumber.VII, FormNumber.VIII, FormNumber.IX, FormNumber.X,
                FormNumber.XI, FormNumber.XII).contains(number))
            throw new ValidationException("This form is not supported by guided injury capture");
        Context context = context(caseId);
        if (!"INJURY".equals(context.natureOfAccident()))
            throw new ValidationException("This guided form path supports injury cases only");
        validateWorkflowPrerequisites(caseId, number);
        requireText(payload, "recordedOn");
        try { java.time.LocalDate.parse(payload.get("recordedOn").toString()); }
        catch (RuntimeException ex) { throw new ValidationException("Recorded date must be a valid date"); }
        requireText(payload, "summary");
        requireChoice(payload, "evidenceDocumentId", context.documents());
        switch (number) {
            case I -> requireText(payload, "accidentCircumstances");
            case II -> { requireText(payload, "rightsDeliveredOn"); requireText(payload, "deliveredBy");
                try { java.time.LocalDate.parse(payload.get("rightsDeliveredOn").toString()); }
                catch (RuntimeException ex) { throw new ValidationException("Rights delivery date must be a valid date"); } }
            case III -> requireText(payload, "driverName");
            case IV -> requireText(payload, "ownerName");
            case V -> requireText(payload, "investigationProgress");
            case VII -> requireText(payload, "investigationConclusion");
            case VIII -> requireText(payload, "sceneFindings");
            case IX -> { requireText(payload, "inspectorName"); requireText(payload, "mechanicalFindings"); }
            case X -> { requireText(payload, "verificationMethod"); requireText(payload, "verificationFindings"); }
            case XII -> { requireText(payload, "victimImpact"); requireText(payload, "recommendations"); }
            default -> { }
        }
        if (EnumSet.of(FormNumber.II, FormNumber.VI, FormNumber.XII).contains(number)) {
            requireChoice(payload, "claimantPersonId", context.claimants());
        }
        if (EnumSet.of(FormNumber.III, FormNumber.IV, FormNumber.IX, FormNumber.X).contains(number)) {
            requireChoice(payload, "vehicleId", context.vehicles());
        }
        Object policyId = payload.get("insurancePolicyId");
        if (policyId != null) requireChoice(payload, "insurancePolicyId", context.policies());
        Object documentId = payload.get("evidenceDocumentId");
        if (documentId != null) requireChoice(payload, "evidenceDocumentId", context.documents());
        if (EnumSet.of(FormNumber.I, FormNumber.V, FormNumber.VII, FormNumber.VIII,
                FormNumber.IX, FormNumber.X).contains(number)) {
            requireChoice(payload, "evidenceDocumentId", context.documents());
        }
        if (number == FormNumber.VI) {
            requireText(payload, "injuryDetails");
            Object age = payload.get("age");
            if (!(age instanceof Number n) || !n.toString().matches("\\d+")
                    || new BigDecimal(n.toString()).compareTo(new BigDecimal("130")) > 0)
                throw new ValidationException("Age must be a whole number between 0 and 130");
            nonNegative(payload, "medicalExpenses"); nonNegative(payload, "monthlyIncome");
        }
        if (number == FormNumber.XI) {
            requireChoice(payload, "insurancePolicyId", context.policies());
            String decision = Objects.toString(payload.get("decision"), "");
            if (!Set.of("OFFER", "CONTEST").contains(decision)) throw new ValidationException("Select offer or contest");
            requireText(payload, "reasons"); nonNegative(payload, "offeredAmount");
        }
        // Snapshot live registry fields and pin the exact source version; caller-supplied snapshots cannot override these.
        payload.putAll(context.caseFields());
        var evidence = documents.get(((Number) payload.get("evidenceDocumentId")).longValue());
        var version = versions.findByDocumentIdAndVersionNumber(evidence.id(), evidence.latestVersionNumber())
                .orElseThrow(() -> new ValidationException("Evidence must have an uploaded version"));
        payload.put("evidenceVersionNumber", version.versionNumber());
        payload.put("evidenceContentHash", version.contentHash().value());
    }

    /** Read-only preview shares the guided path's existing stage checks; it does not validate entered fields. */
    @Transactional(readOnly = true, propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    public void validateWorkflowPrerequisites(Long caseId, FormNumber number) {
        var entity = access.requireCaseRead(caseId);
        if (entity.natureOfAccident() != com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident.INJURY)
            throw new ValidationException("This guided form path supports injury cases only");
        com.tribunaltrack.caseregistry.domain.vo.CaseStatus target = switch (number) {
            case I -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.FAR_FILED;
            case II -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.RIGHTS_DELIVERED;
            case IV -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.FORMS_COLLECTED;
            case V -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.IAR_FILED;
            case VI -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.VICTIM_FORMS_COLLECTED;
            case VII -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.DAR_FILED;
            case XI -> com.tribunaltrack.caseregistry.domain.vo.CaseStatus.INSURER_DECISION;
            default -> null;
        };
        if (target != null && !com.tribunaltrack.workflow.app.WorkflowTransitionService.isLegal(
                entity.status(), target))
            throw new com.tribunaltrack.shared.exception.WorkflowGateException("Guided Form " + number
                    + " is not ready at " + entity.status()
                    + "; follow the existing case workflow before submitting");
        if (number == FormNumber.IV && !forms.existsByCaseIdAndFormNumber(caseId, FormNumber.III))
            throw new com.tribunaltrack.shared.exception.WorkflowGateException("Submit driver particulars (Form III) before owner particulars in this guided workflow");
    }
    private static void requireText(Map<String, Object> payload, String key) {
        if (!(payload.get(key) instanceof String text) || text.isBlank())
            throw new ValidationException(key + " is required");
    }
    private static void requireChoice(Map<String, Object> payload, String key, List<Option> options) {
        Object value = payload.get(key);
        if (!(value instanceof Number n) || options.stream().noneMatch(o -> o.id().toString().equals(n.toString())))
            throw new ValidationException(key + " must reference an authorized record on this case");
    }
    private static void nonNegative(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) return;
        try {
            if (!(value instanceof Number) || new BigDecimal(value.toString()).signum() < 0)
                throw new NumberFormatException();
        } catch (NumberFormatException ex) { throw new ValidationException(key + " must be a non-negative amount"); }
    }
}
