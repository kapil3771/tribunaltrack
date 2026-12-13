package com.tribunaltrack.audit.app;

import static org.junit.jupiter.api.Assertions.*;
import com.tribunaltrack.audit.domain.vo.AuditOutcome;
import com.tribunaltrack.caseregistry.domain.event.CaseRegisteredEvent;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.event.CompensationComputedEvent;
import com.tribunaltrack.compensation.domain.vo.AwardBasis;
import com.tribunaltrack.compensation.domain.vo.CompensationCaseType;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.event.UserProvisionedEvent;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AuditEventMapperTest {

 private final AuditEventMapper mapper = new AuditEventMapper();

 @Test void mapsCaseRegistered() {
  AuditRecordRequest request = mapper.caseRegistered(new CaseRegisteredEvent(1L, "FIR-1", "PS"));
  assertRequest(request, "CASE_REGISTERED", "cases", "1", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsFormSubmitted() {
  assertRequest(mapper.formSubmitted(new FormSubmittedEvent(2L, 1L, FormNumber.I)), "FORM_SUBMITTED",
    "form_submissions", "2", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsCaseStatusChanged() {
  assertRequest(mapper.caseStatusChanged(new CaseStatusChangedEvent(1L, CaseStatus.REGISTERED, CaseStatus.FAR_FILED)),
    "CASE_STATUS_CHANGED", "cases", "1", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsDeadlineApproaching() {
  assertRequest(mapper.deadlineApproaching(new DeadlineApproachingEvent(1L, MilestoneType.IAR, LocalDate.now())),
    "DEADLINE_APPROACHING", "cases", "1", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsDeadlineBreached() {
  assertRequest(mapper.deadlineBreached(new DeadlineBreachedEvent(1L, MilestoneType.DAR, LocalDate.now())),
    "DEADLINE_BREACHED", "cases", "1", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsAwardPassed() {
  assertRequest(mapper.awardPassed(new AwardPassedEvent(5L, 1L, AwardBasis.CONSENT, Money.inr(100))), "AWARD_PASSED",
    "awards", "5", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsDocumentUploaded() {
  assertRequest(mapper.documentUploaded(new DocumentUploadedEvent(6L, 1L, DocumentCategory.FIR_COPY, 1)),
    "DOCUMENT_UPLOADED", "documents", "6", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsCompensationComputed() {
  assertRequest(mapper.compensationComputed(new CompensationComputedEvent(4L, 1L, CompensationCaseType.INJURY,
    Money.inr(100))), "COMPENSATION_COMPUTED", "compensation_computations", "4", AuditOutcome.SUCCESS, null);
 }

 @Test void mapsUserProvisionedWithEventActor() {
  assertRequest(mapper.userProvisioned(new UserProvisionedEvent(9L, "clerk", "TRIBUNAL_CLERK")), "USER_PROVISIONED",
    "users", "9", AuditOutcome.SUCCESS, 9L);
 }

 @Test void mapsUserAuthenticatedWithEventActor() {
  assertRequest(mapper.userAuthenticated(new UserAuthenticatedEvent(9L, "clerk")), "USER_AUTHENTICATED", "users", "9",
    AuditOutcome.SUCCESS, 9L);
 }

 @Test void mapsAuthenticationFailureToAnonymousFailure() {
  AuditRecordRequest request = mapper.authenticationFailed(new AuthenticationFailedEvent("clerk", "bad password"));
  assertRequest(request, "AUTHENTICATION_FAILED", "users", "clerk", AuditOutcome.FAILURE, null);
  assertEquals("AUTHENTICATION_FAILED", request.errorCode());
  assertEquals("bad password", request.errorMessage());
 }

 private static void assertRequest(AuditRecordRequest request, String action, String table, String recordId,
   AuditOutcome outcome, Long userId) {
  assertEquals(action, request.action());
  assertEquals(table, request.subject().tableName());
  assertEquals(recordId, request.subject().recordId());
  assertEquals(outcome, request.outcome());
  assertEquals(userId, request.userId());
 }
}
