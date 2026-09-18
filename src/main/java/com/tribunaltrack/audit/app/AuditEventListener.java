package com.tribunaltrack.audit.app;

import com.tribunaltrack.caseregistry.domain.event.CaseRegisteredEvent;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.event.CompensationComputedEvent;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.event.UserProvisionedEvent;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Success-path audit capture from the eleven published domain events that exist
 * in the repository (Blueprint §8/§11: consumers subscribe after commit; no
 * producer knows its consumers).
 *
 * <p>This is the event half of the Blueprint's "AOP + events" audit requirement.
 * The AOP half captures failures and the one operation with no paired event
 * (document retrieval), so the two mechanisms never record the same operation
 * twice.
 */
@Component
public class AuditEventListener {

    private final AuditService audit;
    private final AuditEventMapper mapper;

    public AuditEventListener(AuditService audit, AuditEventMapper mapper) {
        this.audit = audit;
        this.mapper = mapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void caseRegistered(CaseRegisteredEvent event) {
        audit.record(mapper.caseRegistered(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void formSubmitted(FormSubmittedEvent event) {
        audit.record(mapper.formSubmitted(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void caseStatusChanged(CaseStatusChangedEvent event) {
        audit.record(mapper.caseStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deadlineApproaching(DeadlineApproachingEvent event) {
        audit.record(mapper.deadlineApproaching(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void deadlineBreached(DeadlineBreachedEvent event) {
        audit.record(mapper.deadlineBreached(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void awardPassed(AwardPassedEvent event) {
        audit.record(mapper.awardPassed(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void documentUploaded(DocumentUploadedEvent event) {
        audit.record(mapper.documentUploaded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void compensationComputed(CompensationComputedEvent event) {
        audit.record(mapper.compensationComputed(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void userProvisioned(UserProvisionedEvent event) {
        audit.record(mapper.userProvisioned(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void userAuthenticated(UserAuthenticatedEvent event) {
        audit.record(mapper.userAuthenticated(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void authenticationFailed(AuthenticationFailedEvent event) {
        audit.record(mapper.authenticationFailed(event));
    }
}
