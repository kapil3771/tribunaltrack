package com.tribunaltrack.documents.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.InsurancePolicy;
import com.tribunaltrack.caseregistry.domain.repository.InsurancePolicyRepository;
import com.tribunaltrack.documents.domain.event.DocumentVisibilityChangedEvent;
import com.tribunaltrack.documents.domain.model.DocumentDescriptor;
import com.tribunaltrack.documents.domain.repository.DocumentDescriptorRepository;
import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Visibility management for documents (Patch E3). Deliberately restricted to the
 * document's case creator and oversight roles via
 * {@link CaseAccessService#requireCase(Long)}; participants (insurers, SLSA
 * representatives) therefore cannot reclassify documents. Policy-scoped
 * documents must reference a policy that belongs to the document's case.
 */
@Service
public class DocumentVisibilityService {
    private final DocumentDescriptorRepository documents;
    private final InsurancePolicyRepository policies;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public DocumentVisibilityService(DocumentDescriptorRepository documents,
            InsurancePolicyRepository policies, CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.documents = documents;
        this.policies = policies;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public DocumentDescriptor changeVisibility(Long documentId, DocumentVisibility visibility,
            Long insurancePolicyId, Long actorUserId) {
        DocumentDescriptor document = documents.findById(documentId)
                .orElseThrow(() -> ResourceNotFoundException.of("Document", documentId));
        caseAccess.requireCase(document.caseId());
        Long policyId = validatePolicyScope(document.caseId(), visibility, insurancePolicyId);
        DocumentDescriptor updated = documents.save(document.withVisibility(visibility, policyId));
        events.publishEvent(new DocumentVisibilityChangedEvent(
                updated.id(), updated.caseId(), visibility, policyId, actorUserId));
        return updated;
    }

    private Long validatePolicyScope(Long caseId, DocumentVisibility visibility, Long insurancePolicyId) {
        if (!visibility.isPolicyScoped()) {
            if (insurancePolicyId != null) {
                throw new ValidationException(
                        "Insurance policy is only valid for policy-scoped visibility");
            }
            return null;
        }
        if (insurancePolicyId == null) {
            throw new ValidationException("Policy-scoped visibility requires an insurance policy");
        }
        InsurancePolicy policy = policies.findById(insurancePolicyId)
                .orElseThrow(() -> ResourceNotFoundException.of("InsurancePolicy", insurancePolicyId));
        if (!caseId.equals(policy.caseId())) {
            throw new ValidationException(
                    "Insurance policy " + insurancePolicyId + " does not belong to the document's case");
        }
        return insurancePolicyId;
    }
}
