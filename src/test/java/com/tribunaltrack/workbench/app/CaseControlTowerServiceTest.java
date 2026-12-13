package com.tribunaltrack.workbench.app;

import com.tribunaltrack.appeal.app.AppealService;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import com.tribunaltrack.caseregistry.app.*;
import com.tribunaltrack.caseregistry.app.support.InMemoryCaseParticipantRepository;
import com.tribunaltrack.caseregistry.domain.model.*;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.compensation.app.*;
import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.forms.app.*;
import com.tribunaltrack.forms.domain.model.*;
import com.tribunaltrack.forms.domain.vo.*;
import com.tribunaltrack.identity.domain.model.*;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.*;
import com.tribunaltrack.postaward.app.PostAwardObligationService;
import com.tribunaltrack.procedural.app.*;
import com.tribunaltrack.procedural.domain.model.Hearing;
import com.tribunaltrack.procedural.domain.vo.HearingPurpose;
import com.tribunaltrack.shared.exception.*;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workbench.api.dto.WorkbenchDtos.*;
import com.tribunaltrack.workflow.app.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CaseControlTowerServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CaseRepository cases = mock(CaseRepository.class);
    private final InMemoryCaseParticipantRepository assignments = new InMemoryCaseParticipantRepository();
    private final CaseAccessService access = new CaseAccessService(cases, assignments);
    private final CaseParticipantService participants = mock(CaseParticipantService.class);
    private final StakeholderService stakeholders = mock(StakeholderService.class);
    private final FormSubmissionService forms = mock(FormSubmissionService.class);
    private final FormCaptureService capture = mock(FormCaptureService.class);
    private final FormCopyService copies = mock(FormCopyService.class);
    private final DocumentRetrievalService documents = mock(DocumentRetrievalService.class);
    private final DeadlineQueryService deadlines = mock(DeadlineQueryService.class);
    private final HearingService hearings = mock(HearingService.class);
    private final NoticeService notices = mock(NoticeService.class);
    private final OrderService orders = mock(OrderService.class);
    private final AwardService awards = mock(AwardService.class);
    private final CompensationService computations = mock(CompensationService.class);
    private final AwardWorkspaceService workspace = mock(AwardWorkspaceService.class);
    private final PostAwardObligationService obligations = mock(PostAwardObligationService.class);
    private final SubmissionGateService gates = mock(SubmissionGateService.class);
    private final AppealService appeals = mock(AppealService.class);
    private final AuditLogRepository audit = mock(AuditLogRepository.class);
    private final CaseControlTowerService tower = new CaseControlTowerService(new WorkbenchAuthorization(users), access,
            participants, stakeholders, forms, capture, new FormSubmitterPolicy(), copies, documents, deadlines, hearings,
            notices, orders, awards, computations, workspace, obligations, gates, appeals, audit);
    private Role role;
    private User user;
    @BeforeEach void fixture() {
        when(cases.findById(1L)).thenReturn(Optional.of(Case.rehydrate(1L, FirIdentifier.of("R3/1", null, "Synthetic station", null),
                LocalDate.of(2026,10,22), null, "Synthetic junction", NatureOfAccident.INJURY, CaseStatus.REGISTERED, "r3io")));
        when(cases.findById(2L)).thenReturn(Optional.of(Case.rehydrate(2L, FirIdentifier.of("R3/2", null, "Foreign station", null),
                LocalDate.of(2026,10,22), null, "Foreign junction", NatureOfAccident.INJURY, CaseStatus.REGISTERED, "otherio")));
        login("IO", "CASE_READ");
    }
    private void login(String name, String... permissions) {
        role = Role.create(RoleName.of(name), "Synthetic");
        for (String permission : permissions) role.grant(Permission.create(PermissionCode.of(permission), "Synthetic grant"));
        user = User.rehydrate(9L, Username.of("r3io"), HashedPassword.ofHash("synthetic-only"), "Synthetic", null, role, true, false, null);
        when(users.findById(9L)).thenReturn(Optional.of(user)); TestPrincipals.authenticateAs(9L,"r3io",name,permissions);
    }
    @AfterEach void clear() { TestPrincipals.clear(); }
    @Test void crossCaseIsDeniedBeforeProtectedQueries() {
        assertThrows(AuthorizationException.class, () -> tower.load(2L));
        verifyNoInteractions(forms, documents, hearings, awards);
    }
    @Test void disabledAccountIsDeniedBeforeCaseData() {
        user.disable(); assertThrows(AuthorizationException.class, () -> tower.load(1L)); verifyNoInteractions(forms, documents);
    }
    @Test void currentReadGrantIsRequiredDespiteStalePrincipal() {
        role.revoke(PermissionCode.of("CASE_READ")); assertThrows(AuthorizationException.class, () -> tower.load(1L));
    }
    @Test void revokedAssignmentCannotReadTheTower() {
        login("INSURANCE_OFFICER","CASE_READ");
        var assignment = assignments.save(CaseParticipant.assign(1L,9L,ParticipantRole.INSURER,15L,1L,Instant.now()));
        assertEquals(1L,tower.load(1L).caseRecord().id());
        assignment.revoke(Instant.now()); assignments.save(assignment);
        assertThrows(AuthorizationException.class, () -> tower.load(1L));
    }
    @Test void roleChangeCannotReuseAssignmentOrToken() {
        login("SLSA_REP","CASE_READ");
        assignments.save(CaseParticipant.assign(1L,9L,ParticipantRole.SLSA,null,1L,Instant.now()));
        user.assignRole(Role.create(RoleName.of("ADMIN"),"Changed"));
        assertThrows(AuthorizationException.class, () -> tower.load(1L));
    }
    @Test void unreadableSectionsHaveNoCountsAndNoQueries() {
        var result = tower.load(1L);
        assertTrue(result.metrics().isEmpty()); assertTrue(result.timeline().isEmpty());
        assertTrue(result.sections().stream().allMatch(s -> s.records().isEmpty()));
        verifyNoInteractions(forms, documents, copies, hearings, awards, obligations, audit);
    }
    @Test void actorAndDatePrecisionComeFromStoredRecords() {
        login("IO","CASE_READ","FORM_READ","HEARING_READ");
        Instant submitted = Instant.parse("2026-10-22T10:23:24Z");
        when(forms.list(1L)).thenReturn(List.of(FormSubmission.rehydrate(14L,1L,FormNumber.I,"{}",9L,submitted,FormStatus.SUBMITTED,submitted,9L)));
        var hearing = Hearing.schedule(1L,HearingPurpose.SCRUTINY,LocalDate.of(2026,10,23),null,"Synthetic Court",9L);
        hearing.recordHeld(LocalDate.of(2026,10,23),"Persisted outcome",9L);
        when(hearings.listByCase(1L)).thenReturn(List.of(hearing));
        var result = tower.load(1L);
        var event = result.timeline().stream().filter(e -> e.key().equals("FORM:14")).findFirst().orElseThrow();
        assertEquals(submitted,event.timestamp()); assertEquals("Account #9",event.actor());
        var held = result.timeline().stream().filter(e -> e.key().startsWith("HEARING_HELD")).findFirst().orElseThrow();
        assertNull(held.timestamp()); assertEquals(LocalDate.of(2026,10,23),held.date()); assertEquals("UNKNOWN",held.actor());
        assertEquals(List.of("FORM:14"),result.metrics().stream().filter(m -> m.label().equals("Submitted forms")).findFirst().orElseThrow().recordKeys());
    }
    @Test void participantCopiesDoNotExpandIntoOtherRecipientsSubmissions() {
        login("SLSA_REP","CASE_READ","FORM_COPY_READ","FORM_READ");
        assignments.save(CaseParticipant.assign(1L,9L,ParticipantRole.SLSA,null,1L,Instant.now()));
        var copy = FormCopy.rehydrate(7L,14L,1L,CopyRecipientKind.INTERNAL_USER,9L,"SLSA",CopyStatus.DELIVERED,Instant.now(),null,null);
        when(copies.listForRecipient()).thenReturn(List.of(new CopyView(copy,"VII","R3/1",2L)));
        var result = tower.load(1L);
        assertEquals(1, result.sections().stream().filter(s -> s.key().equals("COPIES")).findFirst().orElseThrow().records().size());
        verify(copies,never()).listForSubmission(anyLong());
    }
    @Test void policyActionRetainsAssignedPolicyAndHonestSingleFormBlocker() {
        login("INSURANCE_OFFICER","CASE_READ","FORM_READ","FORM_SUBMIT","DOCUMENT_READ");
        assignments.save(CaseParticipant.assign(1L,9L,ParticipantRole.INSURER,15L,1L,Instant.now()));
        doThrow(new FormLockedException("Form XI already recorded at case scope")).when(forms).validateSubmissionPrerequisites(1L,FormNumber.XI,15L);
        var action = tower.load(1L).actions().stream().filter(a -> "XI".equals(a.link().formNumber())).findFirst().orElseThrow();
        assertEquals(15L,action.link().policyId()); assertEquals("BLOCKED",action.state()); assertTrue(action.reason().contains("single-form-per-case"));
        assertFalse(action.reason().contains("policy #16"));
    }
    @Test void realPrerequisiteFailureIsShownWithoutChangingCase() {
        login("IO","CASE_READ","FORM_READ","FORM_SUBMIT","DOCUMENT_READ");
        doThrow(new WorkflowGateException("Upload available section 173 evidence")).when(forms).validateSubmissionPrerequisites(1L,FormNumber.VII,null);
        var action = tower.load(1L).actions().stream().filter(a -> "VII".equals(a.link().formNumber())).findFirst().orElseThrow();
        assertEquals("BLOCKED",action.state()); assertEquals("Upload available section 173 evidence",action.reason());
        verify(cases,never()).save(any());
    }
    @Test void adminNeverGetsStatutoryFormOrFinalizationWorkFromRoleAlone() {
        login("ADMIN","CASE_READ","FORM_READ","FORM_SUBMIT","DOCUMENT_READ","AWARD_FINALIZE");
        assertTrue(tower.load(1L).actions().stream().noneMatch(a -> a.link().formNumber() != null || a.key().startsWith("AWARD_REVIEW")));
    }
    @Test void legacyOwnersAreExposedAsAReconciliationBlockerWithoutDeletingAnything() {
        login("IO","CASE_READ","STAKEHOLDER_READ");
        when(stakeholders.listStakeholders(1L)).thenReturn(List.of(CaseStakeholder.of(1L,11L,StakeholderRole.OWNER),CaseStakeholder.of(1L,12L,StakeholderRole.OWNER)));
        assertTrue(tower.load(1L).actions().stream().anyMatch(a -> a.key().equals("OWNER_DISCREPANCY") && a.reason().contains("Preserve")));
        verify(cases,never()).save(any()); verify(stakeholders,never()).removeRole(anyLong(),anyLong(),anyString());
    }
}
