package com.tribunaltrack.workflow.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.ClosureBasis;
import com.tribunaltrack.appeal.domain.repository.AppealRepository;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.exception.WorkflowGateException;
import com.tribunaltrack.workflow.domain.event.CaseClosedEvent;
import com.tribunaltrack.workflow.domain.event.CaseRevivedEvent;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.model.ComplianceLog;
import com.tribunaltrack.workflow.domain.repository.ComplianceLogRepository;
import com.tribunaltrack.workflow.domain.vo.DelayStatus;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.Instant;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reasoned case closure and revival (Decision D,
 * docs/decisions/MACT_POST_AWARD_LIFECYCLE.md; clause 38(3)). Closure is never an
 * unconditional status change: it records a basis and the evidence/order relied
 * on and is audited. Revival restores the exact pre-closure status, so it neither
 * invents a state nor bypasses workflow gates. Neither operation touches award
 * status — closure is independent of {@code AwardStatus.DISBURSED}.
 *
 * <p>Record scope uses {@link CaseAccessService#requireCase(Long)} (creator or
 * oversight); the RBAC permission gate lives on the controller.
 */
@Service
public class CaseClosureService {

    /** Post-award states from which an award can be stayed on appeal. */
    private static final Set<CaseStatus> STAY_ON_APPEAL_SOURCES = Set.of(
            CaseStatus.AWARDED, CaseStatus.DISBURSEMENT_PENDING, CaseStatus.COMPLIANCE_VERIFIED);

    private final CaseRepository cases;
    private final ComplianceLogRepository logs;
    private final ApplicationEventPublisher events;
    private final CaseAccessService caseAccess;
    private final AppealRepository appeals;

    public CaseClosureService(
            CaseRepository cases,
            ComplianceLogRepository logs,
            ApplicationEventPublisher events,
            CaseAccessService caseAccess,
            AppealRepository appeals) {
        this.cases = cases;
        this.logs = logs;
        this.events = events;
        this.caseAccess = caseAccess;
        this.appeals = appeals;
    }

    @Transactional
    public Case close(Long caseId, ClosureBasis basis, String evidenceReference, String reason) {
        if (basis == null) {
            throw new ValidationException("A closure basis is required");
        }
        Case entity = caseAccess.requireCase(caseId);
        CaseStatus source = entity.status();
        if (basis == ClosureBasis.COMPLIANCE_COMPLETED && source != CaseStatus.COMPLIANCE_VERIFIED) {
            throw new WorkflowGateException(
                    "Compliance-completed closure requires the case to be COMPLIANCE_VERIFIED, currently "
                            + source);
        }
        if (basis == ClosureBasis.COMPLIANCE_COMPLETED && appeals.findActiveStay(caseId).isPresent()) {
            throw new WorkflowGateException(
                    "Case " + caseId + " is stayed on appeal; a compliance closure is not permitted "
                            + "while a stay is in force");
        }
        if (basis == ClosureBasis.STAYED_ON_APPEAL && !STAY_ON_APPEAL_SOURCES.contains(source)) {
            throw new WorkflowGateException(
                    "Stay-on-appeal closure requires a post-award case (AWARDED, DISBURSEMENT_PENDING or "
                            + "COMPLIANCE_VERIFIED), currently " + source);
        }
        entity.close(basis, evidenceReference, reason, Instant.now());
        Case saved = cases.save(entity);
        logs.save(ComplianceLog.record(
                caseId,
                MilestoneType.TRANSITION,
                "CLOSED (" + basis.name() + ") | evidence: " + saved.closureEvidenceReference()
                        + (reason == null || reason.isBlank() ? "" : " | " + reason),
                DelayStatus.ON_TIME));
        events.publishEvent(new CaseStatusChangedEvent(caseId, source, CaseStatus.CLOSED));
        events.publishEvent(new CaseClosedEvent(
                caseId, basis, saved.closureEvidenceReference(), saved.closedAt()));
        return saved;
    }

    @Transactional
    public Case revive(Long caseId, String orderReference) {
        Case entity = caseAccess.requireCase(caseId);
        CaseStatus source = entity.status();
        if (source != CaseStatus.CLOSED) {
            throw new WorkflowGateException(
                    "Only a closed case can be revived, currently " + source);
        }
        entity.revive(orderReference, Instant.now());
        Case saved = cases.save(entity);
        logs.save(ComplianceLog.record(
                caseId,
                MilestoneType.TRANSITION,
                "REVIVED -> " + saved.status() + " | order: " + saved.revivalOrderReference(),
                DelayStatus.ON_TIME));
        events.publishEvent(new CaseStatusChangedEvent(caseId, source, saved.status()));
        events.publishEvent(new CaseRevivedEvent(
                caseId, saved.status(), saved.revivalOrderReference(), saved.revivedAt()));
        return saved;
    }
}
