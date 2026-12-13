package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.compensation.api.dto.*;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.*;
import com.tribunaltrack.compensation.domain.repository.AwardWorkspaceRecords.Review;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.documents.domain.model.DocumentVersion;
import com.tribunaltrack.documents.domain.vo.*;
import com.tribunaltrack.identity.app.port.AuthenticatedPrincipal;
import com.tribunaltrack.shared.exception.*;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.workflow.api.AwardGateApi;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AwardServiceTest {
    private final AwardRepository awards=mock(AwardRepository.class);
    private final CompensationComputationRepository computations=mock(CompensationComputationRepository.class);
    private final ApplicationEventPublisher events=mock(ApplicationEventPublisher.class);
    private final AwardGateApi gate=mock(AwardGateApi.class);
    private final CaseAccessService access=mock(CaseAccessService.class);
    private final CompensationAuthorization authorization=mock(CompensationAuthorization.class);
    private final AwardWorkspaceRecords records=mock(AwardWorkspaceRecords.class);
    private final InjuryScenarioService scenarios=mock(InjuryScenarioService.class);
    private final CompensationEvidenceService evidence=mock(CompensationEvidenceService.class);
    private final AwardService service=new AwardService(awards,computations,events,gate,access,authorization,records,scenarios,evidence);
    private Award award;
    private CompensationComputation computation;
    private Case caseEntity;

    @BeforeEach void fixture() {
        var actor=new AuthenticatedPrincipal(9L,"clerk","TRIBUNAL_CLERK",Set.of("AWARD_CREATE","AWARD_FINALIZE"));
        when(authorization.require("AWARD_CREATE")).thenReturn(actor);
        when(authorization.requireTribunal("AWARD_FINALIZE")).thenReturn(actor);
        award=Award.rehydrate(7L,1L,5L,AwardBasis.INQUIRY,Money.inr(100),AwardStatus.DRAFT,null,Money.zero(),"Recorded reasons",null,null);
        computation=CompensationComputation.rehydrate(5L,1L,2L,CompensationCaseType.INJURY,
                List.of(new CompensationLineItem(CompensationHead.TREATMENT_EXPENSES,Money.inr(100))),Money.inr(100),null,false);
        when(awards.findById(7L)).thenReturn(Optional.of(award));
        when(awards.findByIdForUpdate(7L)).thenReturn(Optional.of(award));
        when(awards.save(any())).thenAnswer(i->i.getArgument(0));
        when(computations.findById(5L)).thenReturn(Optional.of(computation));
        caseEntity=mock(Case.class);when(caseEntity.status()).thenReturn(CaseStatus.INQUIRY);
        when(access.requireCase(1L)).thenReturn(caseEntity);
        when(evidence.require(1L,11L,2,null,true)).thenReturn(version());
        when(records.appendReview(any())).thenAnswer(i->i.getArgument(0));
    }
    private DocumentVersion version() { return new DocumentVersion(12L,11L,2,"synthetic-order.pdf","application/pdf",10,
            new StorageKey("synthetic/order"),new ContentHash("a".repeat(64)),9L,Instant.now()); }
    private Review approved(int revision) { return new Review(8L,7L,revision,5L,"APPROVE","Reviewed reasons",
            "Entered assumptions accepted for this recorded order",BigDecimal.TEN,"Amount from operative order",11L,2,"a".repeat(64),9L,Instant.now()); }
    private Award finalizeCurrent() { return service.finalize(7L,9L,LocalDate.now(),Money.inr(10),1,8L); }

    @Test void createUsesWorkflowGateAndRecordsDraftAuthor() {
        var result=service.create(1L,5L,AwardBasis.INQUIRY,"Recorded reasons");
        verify(gate).validateAward(1L);assertEquals(Money.inr(100),result.awardedAmount());assertEquals(9L,result.draftedBy());
        verify(records).appendDraft(argThat(d->d.revision()==1 && d.computationId()==5L && d.recordedBy()==9L));
    }
    @Test void existingAwardCannotBeSilentlyReplaced() {
        when(awards.findByCaseId(1L)).thenReturn(Optional.of(award));
        assertThrows(ValidationException.class,()->service.create(1L,5L,AwardBasis.INQUIRY,"Different reasons"));
        verify(awards,never()).save(any());
    }
    @Test void crossCaseComputationIsRejected() {
        when(computations.findById(5L)).thenReturn(Optional.of(CompensationComputation.rehydrate(5L,99L,2L,
                CompensationCaseType.INJURY,List.of(),Money.inr(100),null,false)));
        assertThrows(ValidationException.class,()->service.create(1L,5L,AwardBasis.INQUIRY,"Recorded reasons"));
    }
    @Test void draftRevisionPreservesOriginalAndInvalidatesEarlierReview() {
        when(records.reviews(7L)).thenReturn(List.of(approved(1)));
        service.revise(7L,new ReviseAwardRequest(1,5L,AwardBasis.INQUIRY,"Corrected reasons"));
        assertEquals(2,award.draftRevision());verify(records,times(2)).appendDraft(any());
        assertThrows(ValidationException.class,()->service.finalize(7L,9L,LocalDate.now(),Money.inr(10),2,8L));
        verify(events,never()).publishEvent(any(AwardPassedEvent.class));
    }
    @Test void approvalRecordsPinnedOrderAndExplicitInterestDecision() {
        var review=service.review(7L,new ReviewAwardRequest(1,"APPROVE","Review complete","Assumptions accepted",
                BigDecimal.TEN,"Order states INR 10",11L,2));
        assertEquals("a".repeat(64),review.orderContentHash());verify(scenarios).requireFinalizable(computation);
    }
    @Test void missingEvidenceBlocksApprovalWithoutRecordingSuccess() {
        doThrow(new ValidationException("Missing treatment source")).when(scenarios).requireFinalizable(computation);
        assertThrows(ValidationException.class,()->service.review(7L,new ReviewAwardRequest(1,"APPROVE","Review",
                "Assumptions decision",BigDecimal.TEN,"Order",11L,2)));
        verify(records,never()).appendReview(any());
    }
    @Test void changedRoleOrPermissionBlocksTransition() {
        when(authorization.requireTribunal("AWARD_FINALIZE")).thenThrow(new AuthorizationException("Role changed"));
        assertThrows(AuthorizationException.class,this::finalizeCurrent);verify(awards,never()).save(any());
    }
    @Test void legacyFinalizeSignatureCannotBypassReview() {
        assertThrows(ValidationException.class,()->service.finalize(7L,9L,LocalDate.now(),Money.inr(10)));
        verify(events,never()).publishEvent(any(AwardPassedEvent.class));
    }
    @Test void staleRevisionAndMissingOrRejectedReviewBlockFinalization() {
        assertThrows(ValidationException.class,()->service.finalize(7L,9L,LocalDate.now(),Money.inr(10),2,8L));
        assertThrows(ValidationException.class,this::finalizeCurrent);
        when(records.reviews(7L)).thenReturn(List.of(approved(1),new Review(9L,7L,1,5L,"CHANGES_REQUESTED","Revise",
                "Needs sources",null,null,null,null,null,9L,Instant.now())));
        assertThrows(ValidationException.class,this::finalizeCurrent);verify(awards,never()).save(any());
    }
    @Test void finalizationRechecksWorkflowGateCurrentStageAndEvidence() {
        when(records.reviews(7L)).thenReturn(List.of(approved(1)));
        doThrow(new ValidationException("Claimant response missing")).when(gate).validateAward(1L);
        assertThrows(ValidationException.class,this::finalizeCurrent);
        reset(gate);when(caseEntity.status()).thenReturn(CaseStatus.INSURER_DECISION);
        assertThrows(ValidationException.class,this::finalizeCurrent);
        when(caseEntity.status()).thenReturn(CaseStatus.INQUIRY);
        doThrow(new ValidationException("Order no longer available")).when(evidence).require(1L,11L,2,"a".repeat(64),true);
        assertThrows(ValidationException.class,this::finalizeCurrent);verify(events,never()).publishEvent(any(AwardPassedEvent.class));
    }
    @Test void interestAndFinalizerMustMatchCurrentReviewedDecision() {
        when(records.reviews(7L)).thenReturn(List.of(approved(1)));
        assertThrows(AuthorizationException.class,()->service.finalize(7L,12L,LocalDate.now(),Money.inr(10),1,8L));
        assertThrows(ValidationException.class,()->service.finalize(7L,9L,LocalDate.now(),Money.inr(11),1,8L));
    }
    @Test void authorizedFinalizationLocksComputationAndPublishesAwardPassedEvent() {
        when(records.reviews(7L)).thenReturn(List.of(approved(1)));
        assertEquals(AwardStatus.FINALIZED,finalizeCurrent().status());
        assertTrue(computation.finalized());verify(computations).save(computation);
        verify(events).publishEvent(any(AwardPassedEvent.class));
        assertThrows(ValidationException.class,()->service.revise(7L,new ReviseAwardRequest(1,5L,AwardBasis.INQUIRY,"Rewrite")));
    }
}
