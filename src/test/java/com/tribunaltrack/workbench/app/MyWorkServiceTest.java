package com.tribunaltrack.workbench.app;

import com.tribunaltrack.caseregistry.api.dto.CaseResponse;
import com.tribunaltrack.caseregistry.app.CaseRegistrationService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.*;
import com.tribunaltrack.forms.app.*;
import com.tribunaltrack.forms.domain.model.FormCopy;
import com.tribunaltrack.forms.domain.vo.*;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.model.*;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.*;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workbench.api.dto.WorkbenchDtos.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MyWorkServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CaseRegistrationService cases = mock(CaseRegistrationService.class);
    private final CaseControlTowerService tower = mock(CaseControlTowerService.class);
    private final FormCopyService copies = mock(FormCopyService.class);
    private final UserAdminService administration = mock(UserAdminService.class);
    private final MyWorkService work = new MyWorkService(new WorkbenchAuthorization(users),cases,tower,copies,administration);
    private Role role;
    private User user;
    @BeforeEach void fixture() { login("OWNER","CASE_READ","FORM_COPY_READ"); }
    private void login(String name, String... permissions) {
        role=Role.create(RoleName.of(name),"Synthetic");
        for(String p:permissions)role.grant(Permission.create(PermissionCode.of(p),"Synthetic"));
        user=User.rehydrate(9L,Username.of("r3user"),HashedPassword.ofHash("synthetic-only"),"Synthetic",null,role,true,false,null);
        when(users.findById(9L)).thenReturn(Optional.of(user));TestPrincipals.authenticateAs(9L,"r3user",name,permissions);
    }
    @AfterEach void clear(){TestPrincipals.clear();}
    @Test void revokedCaseAssignmentCanKeepOnlyHistoricallyAddressedCopies() {
        when(cases.listCases()).thenReturn(List.of());
        when(copies.listForRecipient()).thenReturn(List.of(copy(CopyStatus.DELIVERED,null)));
        var result=work.load();
        assertTrue(result.cases().isEmpty());assertEquals(1,result.items().size());
        assertEquals("RECEIVED_COPIES",result.items().get(0).link().section());
        assertEquals("AVAILABLE",result.items().get(0).state());verifyNoInteractions(tower);
    }
    @Test void pendingAndFailedCopiesCannotBecomeAcknowledgementWork() {
        when(copies.listForRecipient()).thenReturn(List.of(copy(CopyStatus.PENDING,null)));
        assertEquals("BLOCKED",work.load().items().get(0).state());
    }
    @Test void acknowledgedCopiesLeaveTheOutstandingQueue() {
        when(copies.listForRecipient()).thenReturn(List.of(copy(CopyStatus.ACKNOWLEDGED,Instant.now())));
        assertTrue(work.load().items().isEmpty());
    }
    @Test void disabledAccountReturnsNoProtectedFeed() {
        user.disable();assertThrows(AuthorizationException.class,work::load);verifyNoInteractions(cases,copies,tower,administration);
    }
    @Test void revokedReadGrantDoesNotInvokeCaseOrCopyProjection() {
        role.revoke(PermissionCode.of("CASE_READ"));role.revoke(PermissionCode.of("FORM_COPY_READ"));
        assertTrue(work.load().items().isEmpty());verifyNoInteractions(cases,copies,tower);
    }
    @Test void queueCountsUseActualActionsAndSourcedDates() {
        var entity=Case.rehydrate(1L,FirIdentifier.of("R3/1",null,"Synthetic",null),LocalDate.of(2026,10,22),null,"Synthetic",NatureOfAccident.INJURY,CaseStatus.REGISTERED,"io");
        when(cases.listCases()).thenReturn(List.of(entity));
        var actions=List.of(new Action("III","My forms","Complete III","AVAILABLE","Current prerequisite",null,CaseControlTowerService.link(1L,"FORMS",null)),
                new Action("IV","My forms","Complete IV","BLOCKED","Await III",LocalDate.now().minusDays(1),CaseControlTowerService.link(1L,"FORMS",null)));
        when(tower.load(1L)).thenReturn(new Tower(CaseResponse.from(entity),"io","OWNER",null,null,null,List.of(),actions,List.of(),List.of(),List.of(),List.of(),Instant.now(),List.of()));
        var q=work.load().queues().get(0);
        assertEquals(2,q.total());assertEquals(1,q.available());assertEquals(1,q.blocked());assertEquals(1,q.overdue());
    }
    @Test void adminOperationsAreAccountExceptionsWithoutStatutoryRights() {
        login("ADMIN","USER_READ");
        var disabled=User.rehydrate(17L,Username.of("disabled.demo"),HashedPassword.ofHash("synthetic-only"),"Synthetic",null,role,false,false,null);
        when(administration.listUsers()).thenReturn(List.of(user,disabled));
        var result=work.load();assertEquals(1,result.items().size());
        assertEquals("Operations",result.items().get(0).queue());assertEquals("ADMIN",result.items().get(0).link().section());
        verifyNoInteractions(cases,tower);
    }
    @Test void clerkProceedingsUseOnlyVisibleUnfinishedRecordsWithoutInventingDeadlines() {
        login("TRIBUNAL_CLERK","CASE_READ","HEARING_MANAGE","ORDER_MANAGE","NOTICE_MANAGE");
        proceedings();
        var result=work.load();
        assertEquals(4,result.items().size());
        assertTrue(result.items().stream().allMatch(w -> "Proceedings".equals(w.queue()) && w.dueDate()==null));
        assertEquals(Set.of(11L,13L,14L,16L),result.items().stream().map(w -> w.link().resourceId()).collect(java.util.stream.Collectors.toSet()));
        assertTrue(result.items().stream().allMatch(w -> w.caseId()==1L && "REVIEW_REQUIRED".equals(w.state())));
    }
    @Test void removedManagementGrantsImmediatelyRemoveProceedingsWork() {
        login("TRIBUNAL_CLERK","CASE_READ","HEARING_MANAGE","ORDER_MANAGE","NOTICE_MANAGE");
        proceedings();assertEquals(4,work.load().items().size());
        role.revoke(PermissionCode.of("HEARING_MANAGE"));role.revoke(PermissionCode.of("ORDER_MANAGE"));role.revoke(PermissionCode.of("NOTICE_MANAGE"));
        assertTrue(work.load().items().isEmpty());
    }
    @Test void adminManagementPermissionsDoNotConferTheClerksProceedingsQueue() {
        login("ADMIN","CASE_READ","HEARING_MANAGE","ORDER_MANAGE","NOTICE_MANAGE");
        proceedings();assertTrue(work.load().items().isEmpty());
    }
    private void proceedings() {
        var entity=Case.rehydrate(1L,FirIdentifier.of("R3/1",null,"Synthetic",null),LocalDate.of(2026,10,22),null,"Synthetic",NatureOfAccident.INJURY,CaseStatus.TRIBUNAL_REVIEW,"io");
        when(cases.listCases()).thenReturn(List.of(entity));
        var rows=List.of(proceeding(11L,"HEARING","SCHEDULED"),proceeding(12L,"HEARING","HELD"),
                proceeding(13L,"ORDER","DRAFT"),proceeding(14L,"ORDER","PRONOUNCED"),proceeding(15L,"ORDER","CERTIFIED_COPY_ISSUED"),
                proceeding(16L,"NOTICE","FAILED"),proceeding(17L,"NOTICE","ACKNOWLEDGED"));
        when(tower.load(1L)).thenReturn(new Tower(CaseResponse.from(entity),"io","Registry oversight",null,null,null,List.of(),List.of(),
                List.of(new Section("PROCEEDINGS","Recorded proceedings",null,rows)),List.of(),List.of(),List.of(),Instant.now(),List.of()));
    }
    private RecordRow proceeding(long id,String kind,String state) {
        String section=switch(kind){case "HEARING" -> "HEARINGS";case "ORDER" -> "ORDERS";default -> "NOTICES";};
        return new RecordRow(kind+":"+id,kind,"Synthetic "+kind,state,"Stored source and scheduled date",null,"Account #9",CaseControlTowerService.link(1L,section,id));
    }
    private CopyView copy(CopyStatus status,Instant acknowledged) {
        return new CopyView(FormCopy.rehydrate(7L,14L,1L,CopyRecipientKind.INTERNAL_USER,9L,"Owner",status,
                status==CopyStatus.PENDING?null:Instant.now(),acknowledged,null),"III","R3/1",9L);
    }
}
