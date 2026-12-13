package com.tribunaltrack.audit.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantAssignedEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseParticipantRevokedEvent;
import com.tribunaltrack.caseregistry.domain.event.CaseRegisteredEvent;
import com.tribunaltrack.caseregistry.domain.event.StakeholderCorrectedEvent;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.ParticipantRole;
import com.tribunaltrack.caseregistry.domain.vo.ClosureBasis;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.event.AwardDisbursedEvent;
import com.tribunaltrack.compensation.domain.event.MacadInstrumentRecordedEvent;
import com.tribunaltrack.compensation.domain.event.CompensationComputedEvent;
import com.tribunaltrack.compensation.domain.vo.AwardBasis;
import com.tribunaltrack.compensation.domain.vo.CompensationCaseType;
import com.tribunaltrack.documents.domain.event.DocumentUploadedEvent;
import com.tribunaltrack.documents.domain.event.DocumentVisibilityChangedEvent;
import com.tribunaltrack.documents.domain.vo.DocumentCategory;
import com.tribunaltrack.documents.domain.vo.DocumentVisibility;
import com.tribunaltrack.forms.domain.event.FormSubmittedEvent;
import com.tribunaltrack.forms.domain.vo.FormNumber;
import com.tribunaltrack.identity.domain.event.AuthenticationFailedEvent;
import com.tribunaltrack.identity.domain.event.UserAuthenticatedEvent;
import com.tribunaltrack.identity.domain.event.UserProvisionedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationRecordedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationStatusChangedEvent;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.workflow.domain.event.CaseStatusChangedEvent;
import com.tribunaltrack.workflow.domain.event.CaseClosedEvent;
import com.tribunaltrack.workflow.domain.event.CaseRevivedEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineApproachingEvent;
import com.tribunaltrack.workflow.domain.event.DeadlineBreachedEvent;
import com.tribunaltrack.workflow.domain.vo.MilestoneType;
import java.time.LocalDate;
import java.time.Instant;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.event.TransactionalEventListener;

class AuditEventListenerTest {

 private final AuditService audit = mock(AuditService.class);
 private final AuditEventListener listener = new AuditEventListener(audit, new AuditEventMapper());

 @Test void consumesExactlyTheThirtyFourPublishedEvents() {
  long consumers = Arrays.stream(AuditEventListener.class.getDeclaredMethods())
    .filter(method -> method.isAnnotationPresent(TransactionalEventListener.class))
    .count();
  assertEquals(34, consumers);
 }

 @Test void consumesEachPublishedEvent() {
  listener.caseRegistered(new CaseRegisteredEvent(1L, "FIR-1", "PS"));
  listener.formSubmitted(new FormSubmittedEvent(2L, 1L, FormNumber.I));
  listener.caseStatusChanged(new CaseStatusChangedEvent(1L, CaseStatus.REGISTERED, CaseStatus.FAR_FILED));
  listener.deadlineApproaching(new DeadlineApproachingEvent(1L, MilestoneType.IAR, LocalDate.now()));
  listener.deadlineBreached(new DeadlineBreachedEvent(1L, MilestoneType.DAR, LocalDate.now()));
  listener.awardPassed(new AwardPassedEvent(5L, 1L, AwardBasis.CONSENT, Money.inr(100)));
  listener.awardDisbursed(new AwardDisbursedEvent(5L, 1L));
  listener.documentUploaded(new DocumentUploadedEvent(6L, 1L, DocumentCategory.FIR_COPY, 1));
  listener.documentVisibilityChanged(new DocumentVisibilityChangedEvent(
    6L, 1L, DocumentVisibility.ASSIGNED_INSURER_POLICY, 3L, 9L));
  listener.compensationComputed(new CompensationComputedEvent(4L, 1L, CompensationCaseType.INJURY, Money.inr(100)));
  listener.userProvisioned(new UserProvisionedEvent(9L, "clerk", "TRIBUNAL_CLERK"));
  listener.userAuthenticated(new UserAuthenticatedEvent(9L, "clerk"));
  listener.authenticationFailed(new AuthenticationFailedEvent("clerk", "bad password"));
  listener.caseParticipantAssigned(
    new CaseParticipantAssignedEvent(7L, 1L, 9L, ParticipantRole.INSURER, 3L, 9L));
  listener.caseParticipantRevoked(
    new CaseParticipantRevokedEvent(7L, 1L, 9L, ParticipantRole.INSURER, 9L));
  listener.stakeholderCorrected(new StakeholderCorrectedEvent(11L, 1L, 9L,
    "enc:v1:synthetic-before", "enc:v1:synthetic-after"));
  listener.postAwardObligationRecorded(
    new PostAwardObligationRecordedEvent(8L, 1L, "MODE_OF_RELEASE"));
  listener.postAwardObligationStatusChanged(
    new PostAwardObligationStatusChangedEvent(8L, 1L, "COMPLETED", "COMPLETED"));
  listener.caseClosed(new CaseClosedEvent(1L, ClosureBasis.COMPLIANCE_COMPLETED, "EVID-1", Instant.now()));
  listener.caseRevived(new CaseRevivedEvent(1L, CaseStatus.COMPLIANCE_VERIFIED, "ORDER-1", Instant.now()));
  listener.macadInstrumentRecorded(new MacadInstrumentRecordedEvent(10L, 1L, 5L, "order", 2));
  verify(audit, times(21)).record(any(AuditRecordRequest.class));
 }
}
