package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.domain.vo.AuditSubject;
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

    public AuditRecordRequest formSubmitted(FormSubmittedEvent event) {
        return AuditRecordRequest.success("FORM_SUBMITTED",
                new AuditSubject("form_submissions", event.submissionId().toString()));
    }

    public AuditRecordRequest caseStatusChanged(CaseStatusChangedEvent event) {
        return AuditRecordRequest.success("CASE_STATUS_CHANGED", new AuditSubject("cases", event.caseId().toString()));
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

    public AuditRecordRequest documentUploaded(DocumentUploadedEvent event) {
        return AuditRecordRequest.success("DOCUMENT_UPLOADED",
                new AuditSubject("documents", event.documentId().toString()));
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
}
