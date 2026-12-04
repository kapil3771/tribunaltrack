package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantAssignedEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantRevokedEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseRegisteredEvent;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.event.AwardDisbursedEvent;
import com.tribunaltrack.compensation.domain.event.MacadInstrumentRecordedEvent;
import com.tribunaltrack.compensation.domain.event.CompensationComputedEvent;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.event.DocumentVisibilityChangedEvent;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationRecordedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationStatusChangedEvent;
import com.tribunaltrack.procedural.domain.event.EvidenceRecordedEvent;
import com.tribunaltrack.procedural.domain.event.HearingScheduledEvent;
import com.tribunaltrack.procedural.domain.event.HearingStatusChangedEvent;
import com.tribunaltrack.procedural.domain.event.NoticeRecordedEvent;
import com.tribunaltrack.procedural.domain.event.NoticeStatusChangedEvent;
import com.tribunaltrack.procedural.domain.event.OrderRecordedEvent;
import com.tribunaltrack.procedural.domain.event.OrderStatusChangedEvent;
import com.tribunaltrack.appeal.domain.event.AppealFiledEvent;
import com.tribunaltrack.appeal.domain.event.AppealStatusChangedEvent;
import com.tribunaltrack.compensation.domain.event.DisbursementPaymentRecordedEvent;
import com.tribunaltrack.compensation.domain.event.DisbursementReconciledEvent;
import com.tribunaltrack.compensation.domain.event.MacadMaturedSettledEvent;
import com.tribunaltrack.compensation.domain.event.MacadPaymentRecordedEvent;
import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.event.UserProvisionedEvent;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.CaseClosedEvent;
import com.tribunaltrack.workflow.domain.event.CaseRevivedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import org.springframework.stereotype.Component;

/**
 * Maps each consumed domain event to one audit capture command, using only the
 * fields the event actually carries (verified against the event classes; no
 * payload field is invented).
 *
 * <p>Subject derivation is a documented technical decision: an event that
 * identifies its own record maps to that record's table and id, while an event
 * that identifies only its case (case status changes and deadline events) is
 * audited against {@code cases} with the case id as the record.
 */
@Component
public class AuditEventMapper {

    public AuditRecordRequest caseRegistered(CaseRegisteredEvent event) {
        return AuditRecordRequest.success("CASE_REGISTERED", new AuditSubject("cases", event.caseId().toString()));
    }

    public AuditRecordRequest caseParticipantAssigned(CaseParticipantAssignedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"userId\":" + event.userId()
                + ",\"participantRole\":\"" + event.participantRole() + "\""
                + ",\"insurancePolicyId\":"
                + (event.insurancePolicyId() == null ? "null" : event.insurancePolicyId()) + "}";
        return new AuditRecordRequest("CASE_PARTICIPANT_ASSIGNED",
                new AuditSubject("case_participants", event.participantId().toString()),
                AuditOutcome.SUCCESS, event.actorUserId(), null, after, null, null);
    }

    public AuditRecordRequest caseParticipantRevoked(CaseParticipantRevokedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"userId\":" + event.userId()
                + ",\"participantRole\":\"" + event.participantRole() + "\"}";
        return new AuditRecordRequest("CASE_PARTICIPANT_REVOKED",
                new AuditSubject("case_participants", event.participantId().toString()),
                AuditOutcome.SUCCESS, event.actorUserId(), null, after, null, null);
    }

    public AuditRecordRequest formSubmitted(FormSubmittedEvent event) {
        return AuditRecordRequest.success("FORM_SUBMITTED",
                new AuditSubject("form_submissions", event.submissionId().toString()));
    }

    public AuditRecordRequest caseStatusChanged(CaseStatusChangedEvent event) {
        return AuditRecordRequest.success("CASE_STATUS_CHANGED", new AuditSubject("cases", event.caseId().toString()));
    }

    public AuditRecordRequest caseClosed(CaseClosedEvent event) {
        String after = "{\"basis\":\"" + event.basis()
                + "\",\"evidenceReference\":\"" + event.evidenceReference() + "\"}";
        return new AuditRecordRequest("CASE_CLOSED", new AuditSubject("cases", event.caseId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest caseRevived(CaseRevivedEvent event) {
        String after = "{\"restoredStatus\":\"" + event.restoredStatus()
                + "\",\"orderReference\":\"" + event.orderReference() + "\"}";
        return new AuditRecordRequest("CASE_REVIVED", new AuditSubject("cases", event.caseId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest deadlineApproaching(DeadlineApproachingEvent event) {
        return AuditRecordRequest.success("DEADLINE_APPROACHING", new AuditSubject("cases", event.caseId().toString()));
    }

    public AuditRecordRequest deadlineBreached(DeadlineBreachedEvent event) {
        return AuditRecordRequest.success("DEADLINE_BREACHED", new AuditSubject("cases", event.caseId().toString()));
    }

    public AuditRecordRequest awardPassed(AwardPassedEvent event) {
        return AuditRecordRequest.success("AWARD_PASSED", new AuditSubject("awards", event.awardId().toString()));
    }

    public AuditRecordRequest awardDisbursed(AwardDisbursedEvent event) {
        return AuditRecordRequest.success("AWARD_DISBURSED", new AuditSubject("awards", event.awardId().toString()));
    }

    public AuditRecordRequest macadInstrumentRecorded(MacadInstrumentRecordedEvent event) {
        String after = "{\"awardId\":" + event.awardId()
                + ",\"orderReference\":\"" + event.orderReference()
                + "\",\"termCount\":" + event.termCount() + "}";
        return new AuditRecordRequest("MACAD_INSTRUMENT_RECORDED",
                new AuditSubject("macad_instruments", event.instrumentId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest postAwardObligationRecorded(PostAwardObligationRecordedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"category\":\"" + event.category() + "\"}";
        return new AuditRecordRequest("POST_AWARD_OBLIGATION_RECORDED",
                new AuditSubject("post_award_obligations", event.obligationId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest postAwardObligationStatusChanged(
            PostAwardObligationStatusChangedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"transition\":\"" + event.transition() + "\""
                + ",\"status\":\"" + event.status() + "\"}";
        return new AuditRecordRequest("POST_AWARD_OBLIGATION_STATUS_CHANGED",
                new AuditSubject("post_award_obligations", event.obligationId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest documentUploaded(DocumentUploadedEvent event) {
        return AuditRecordRequest.success("DOCUMENT_UPLOADED",
                new AuditSubject("documents", event.documentId().toString()));
    }

    public AuditRecordRequest documentVisibilityChanged(DocumentVisibilityChangedEvent event) {
        String after = "{\"documentId\":" + event.documentId()
                + ",\"caseId\":" + event.caseId()
                + ",\"visibility\":\"" + event.visibility() + "\""
                + ",\"insurancePolicyId\":"
                + (event.insurancePolicyId() == null ? "null" : event.insurancePolicyId()) + "}";
        return new AuditRecordRequest("DOCUMENT_VISIBILITY_CHANGED",
                new AuditSubject("documents", event.documentId().toString()),
                AuditOutcome.SUCCESS, event.actorUserId(), null, after, null, null);
    }

    public AuditRecordRequest compensationComputed(CompensationComputedEvent event) {
        return AuditRecordRequest.success("COMPENSATION_COMPUTED",
                new AuditSubject("compensation_computations", event.computationId().toString()));
    }

    public AuditRecordRequest userProvisioned(UserProvisionedEvent event) {
        return AuditRecordRequest.successFor("USER_PROVISIONED", new AuditSubject("users", event.userId().toString()),
                event.userId());
    }

    public AuditRecordRequest userAuthenticated(UserAuthenticatedEvent event) {
        return AuditRecordRequest.successFor("USER_AUTHENTICATED", new AuditSubject("users", event.userId().toString()),
                event.userId());
    }

    public AuditRecordRequest authenticationFailed(AuthenticationFailedEvent event) {
        return AuditRecordRequest.failure("AUTHENTICATION_FAILED",
                new AuditSubject("users", event.attemptedUsername()), null, "AUTHENTICATION_FAILED", event.reason());
    }

    public AuditRecordRequest noticeRecorded(NoticeRecordedEvent event) {
        return AuditRecordRequest.success("NOTICE_RECORDED",
                new AuditSubject("notices", event.noticeId().toString()));
    }

    public AuditRecordRequest noticeStatusChanged(NoticeStatusChangedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"transition\":\"" + event.transition() + "\""
                + ",\"status\":\"" + event.status() + "\"}";
        return new AuditRecordRequest("NOTICE_STATUS_CHANGED",
                new AuditSubject("notices", event.noticeId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest hearingScheduled(HearingScheduledEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"purpose\":\"" + event.purpose() + "\"}";
        return new AuditRecordRequest("HEARING_SCHEDULED",
                new AuditSubject("hearings", event.hearingId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest hearingStatusChanged(HearingStatusChangedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"transition\":\"" + event.transition() + "\""
                + ",\"status\":\"" + event.status() + "\"}";
        return new AuditRecordRequest("HEARING_STATUS_CHANGED",
                new AuditSubject("hearings", event.hearingId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest orderRecorded(OrderRecordedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"orderType\":\"" + event.orderType() + "\"}";
        return new AuditRecordRequest("ORDER_RECORDED",
                new AuditSubject("reasoned_orders", event.orderId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest orderStatusChanged(OrderStatusChangedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"transition\":\"" + event.transition() + "\""
                + ",\"status\":\"" + event.status() + "\"}";
        return new AuditRecordRequest("ORDER_STATUS_CHANGED",
                new AuditSubject("reasoned_orders", event.orderId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest evidenceRecorded(EvidenceRecordedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"evidenceType\":\"" + event.evidenceType() + "\"}";
        return new AuditRecordRequest("EVIDENCE_RECORDED",
                new AuditSubject("evidence_records", event.evidenceId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest appealFiled(AppealFiledEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"forum\":\"" + event.forum() + "\"}";
        return new AuditRecordRequest("APPEAL_FILED",
                new AuditSubject("appeals", event.appealId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest appealStatusChanged(AppealStatusChangedEvent event) {
        String after = "{\"caseId\":" + event.caseId()
                + ",\"transition\":\"" + event.transition() + "\""
                + ",\"status\":\"" + event.status() + "\"}";
        return new AuditRecordRequest("APPEAL_STATUS_CHANGED",
                new AuditSubject("appeals", event.appealId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest disbursementPaymentRecorded(DisbursementPaymentRecordedEvent event) {
        String after = "{\"awardId\":" + event.awardId() + ",\"caseId\":" + event.caseId() + "}";
        return new AuditRecordRequest("DISBURSEMENT_PAYMENT_RECORDED",
                new AuditSubject("disbursement_payments", event.paymentId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest disbursementReconciled(DisbursementReconciledEvent event) {
        String after = "{\"awardId\":" + event.awardId()
                + ",\"paymentCount\":" + event.paymentCount()
                + ",\"unmatchedCount\":" + event.unmatchedCount() + "}";
        return new AuditRecordRequest("DISBURSEMENT_RECONCILED",
                new AuditSubject("awards", event.awardId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest macadPaymentRecorded(MacadPaymentRecordedEvent event) {
        String after = "{\"instrumentId\":" + event.instrumentId()
                + ",\"caseId\":" + event.caseId() + "}";
        return new AuditRecordRequest("MACAD_PAYMENT_RECORDED",
                new AuditSubject("macad_payments", event.paymentId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }

    public AuditRecordRequest macadMaturedSettled(MacadMaturedSettledEvent event) {
        String after = "{\"caseId\":" + event.caseId() + "}";
        return new AuditRecordRequest("MACAD_MATURED_SETTLED",
                new AuditSubject("macad_instruments", event.instrumentId().toString()),
                AuditOutcome.SUCCESS, null, null, after, null, null);
    }
}
