package com.tribunaltrack.audit.app;

import com.tribunaltrack.caseregistry.domain.event.CaseRegisteredEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantAssignedEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantRevokedEvent;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.event.AwardDisbursedEvent;
import com.tribunaltrack.compensation.domain.event.MacadInstrumentRecordedEvent;
import com.tribunaltrack.compensation.domain.event.CompensationComputedEvent;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.event.DocumentVisibilityChangedEvent;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationRecordedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationStatusChangedEvent;
import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.event.UserProvisionedEvent;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.CaseClosedEvent;
import com.tribunaltrack.workflow.domain.event.CaseRevivedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Success-path audit capture from the published domain events that exist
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

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void stakeholderCorrected(com.tribunaltrack.caseregistry.domain.event.StakeholderCorrectedEvent event) {
        audit.record(new AuditRecordRequest("STAKEHOLDER_CORRECTED",
                new com.tribunaltrack.audit.domain.vo.AuditSubject("persons", event.personId().toString()),
                com.tribunaltrack.audit.domain.vo.AuditOutcome.SUCCESS, event.actorUserId(),
                "{\"encrypted\":\"" + event.encryptedBefore() + "\"}",
                "{\"encrypted\":\"" + event.encryptedAfter() + "\"}", null, null));
    }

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
    public void caseParticipantAssigned(CaseParticipantAssignedEvent event) {
        audit.record(mapper.caseParticipantAssigned(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void caseParticipantRevoked(CaseParticipantRevokedEvent event) {
        audit.record(mapper.caseParticipantRevoked(event));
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
    public void caseClosed(CaseClosedEvent event) {
        audit.record(mapper.caseClosed(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void caseRevived(CaseRevivedEvent event) {
        audit.record(mapper.caseRevived(event));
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
    public void awardDisbursed(AwardDisbursedEvent event) {
        audit.record(mapper.awardDisbursed(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void macadInstrumentRecorded(MacadInstrumentRecordedEvent event) {
        audit.record(mapper.macadInstrumentRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void documentUploaded(DocumentUploadedEvent event) {
        audit.record(mapper.documentUploaded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void documentVisibilityChanged(DocumentVisibilityChangedEvent event) {
        audit.record(mapper.documentVisibilityChanged(event));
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

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void postAwardObligationRecorded(PostAwardObligationRecordedEvent event) {
        audit.record(mapper.postAwardObligationRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void postAwardObligationStatusChanged(PostAwardObligationStatusChangedEvent event) {
        audit.record(mapper.postAwardObligationStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void noticeRecorded(
            com.tribunaltrack.procedural.domain.event.NoticeRecordedEvent event) {
        audit.record(mapper.noticeRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void noticeStatusChanged(
            com.tribunaltrack.procedural.domain.event.NoticeStatusChangedEvent event) {
        audit.record(mapper.noticeStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void hearingScheduled(
            com.tribunaltrack.procedural.domain.event.HearingScheduledEvent event) {
        audit.record(mapper.hearingScheduled(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void hearingStatusChanged(
            com.tribunaltrack.procedural.domain.event.HearingStatusChangedEvent event) {
        audit.record(mapper.hearingStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void orderRecorded(
            com.tribunaltrack.procedural.domain.event.OrderRecordedEvent event) {
        audit.record(mapper.orderRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void orderStatusChanged(
            com.tribunaltrack.procedural.domain.event.OrderStatusChangedEvent event) {
        audit.record(mapper.orderStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void evidenceRecorded(
            com.tribunaltrack.procedural.domain.event.EvidenceRecordedEvent event) {
        audit.record(mapper.evidenceRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void appealFiled(
            com.tribunaltrack.appeal.domain.event.AppealFiledEvent event) {
        audit.record(mapper.appealFiled(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void appealStatusChanged(
            com.tribunaltrack.appeal.domain.event.AppealStatusChangedEvent event) {
        audit.record(mapper.appealStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void disbursementPaymentRecorded(
            com.tribunaltrack.compensation.domain.event.DisbursementPaymentRecordedEvent event) {
        audit.record(mapper.disbursementPaymentRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void disbursementReconciled(
            com.tribunaltrack.compensation.domain.event.DisbursementReconciledEvent event) {
        audit.record(mapper.disbursementReconciled(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void macadPaymentRecorded(
            com.tribunaltrack.compensation.domain.event.MacadPaymentRecordedEvent event) {
        audit.record(mapper.macadPaymentRecorded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void macadMaturedSettled(
            com.tribunaltrack.compensation.domain.event.MacadMaturedSettledEvent event) {
        audit.record(mapper.macadMaturedSettled(event));
    }
}
