package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.compensation.domain.event.AwardDisbursedEvent;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.*;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.shared.vo.Money;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.context.ApplicationEventPublisher;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaymentEvidenceServiceTest {
    private final AwardRepository awards=mock(AwardRepository.class);
    private final ClaimantAllocationRepository allocations=mock(ClaimantAllocationRepository.class);
    private final DisbursementPaymentRepository payments=mock(DisbursementPaymentRepository.class);
    private final CompensationEvidenceService evidence=mock(CompensationEvidenceService.class);
    private final AwardDepositRepository deposits=mock(AwardDepositRepository.class);
    private final MacadInstrumentRepository instruments=mock(MacadInstrumentRepository.class);
    private final ApplicationEventPublisher events=mock(ApplicationEventPublisher.class);
    private final PaymentEvidenceService service=new PaymentEvidenceService(awards,allocations,payments,
            mock(PersonRepository.class),mock(CaseAccessService.class),events);
    private Award award;
    @BeforeEach void fixture() {
        service.workspaceEvidence(evidence,instruments,deposits);
        award=Award.rehydrate(1L,2L,3L,AwardBasis.CONSENT,Money.inr(100),AwardStatus.DISBURSEMENT_PENDING,
                LocalDate.now(),Money.inr(10),"Recorded order",9L,null);
        when(awards.findByIdForUpdate(1L)).thenReturn(Optional.of(award));
        when(allocations.findByAwardId(1L)).thenReturn(List.of(new ClaimantAllocation(1L,1L,4L,Money.inr(70),Money.inr(40))));
        when(deposits.findByAwardId(1L)).thenReturn(Optional.of(new AwardDeposit(1L,1L,Money.inr(110),LocalDate.now(),DepositStatus.COMPLETE,9L)));
        when(instruments.findByAwardId(1L)).thenReturn(List.of(MacadInstrument.create(2L,1L,"Order","Synthetic FDR",Money.inr(40),LocalDate.now(),
                List.of(new MacadInstrumentTerm(null,null,1,LocalDate.now().plusYears(1),Money.inr(40),"Supplied term")))));
    }
    private DisbursementPayment payment(Long recipient,int amount,boolean linked) {
        return DisbursementPayment.record(1L,2L,recipient,"Synthetic recipient",Money.inr(amount),LocalDate.now(),"Payer",PaymentMethod.NEFT,"Ref",9L)
                .withEvidence(linked?new DisbursementPayment.Evidence(5L,1,"c".repeat(64)):null);
    }
    @Test void allocationWithNoPaymentsRemainsPending() {
        service.reconcile(1L);assertEquals(AwardStatus.DISBURSEMENT_PENDING,award.status());verify(events,never()).publishEvent(any(AwardDisbursedEvent.class));
    }
    @Test void reportedPaymentWithoutUploadDoesNotEstablishDisbursement() {
        var payment=payment(4L,70,false);when(payments.findByAwardId(1L)).thenReturn(List.of(payment));
        var result=service.reconcile(1L);assertEquals(Money.inr(70),result.totalPaid());assertEquals(Money.zero(),result.evidencedPaid());
        assertEquals(1,result.unmatchedCount());assertEquals(PaymentReconciliationStatus.UNMATCHED,payment.status());assertEquals(AwardStatus.DISBURSEMENT_PENDING,award.status());
    }
    @Test void partialEvidenceAndUnmatchedRecipientStayPending() {
        when(payments.findByAwardId(1L)).thenReturn(List.of(payment(4L,30,true)));
        assertEquals(1,service.reconcile(1L).partialCount());assertEquals(AwardStatus.DISBURSEMENT_PENDING,award.status());
        when(payments.findByAwardId(1L)).thenReturn(List.of(payment(null,70,true)));
        assertEquals(1,service.reconcile(1L).unmatchedCount());assertEquals(AwardStatus.DISBURSEMENT_PENDING,award.status());
    }
    @Test void missingProtectedInstrumentOrOrderInterestDepositStaysPending() {
        when(payments.findByAwardId(1L)).thenReturn(List.of(payment(4L,70,true)));
        when(instruments.findByAwardId(1L)).thenReturn(List.of());service.reconcile(1L);assertEquals(AwardStatus.DISBURSEMENT_PENDING,award.status());
        when(deposits.findByAwardId(1L)).thenReturn(Optional.of(new AwardDeposit(1L,1L,Money.inr(100),LocalDate.now(),DepositStatus.COMPLETE,9L)));
        service.reconcile(1L);assertEquals(AwardStatus.DISBURSEMENT_PENDING,award.status());
    }
    @Test void completeEvidenceAndProtectedInstrumentEstablishDisbursementExactlyOnce() {
        when(payments.findByAwardId(1L)).thenReturn(List.of(payment(4L,70,true)));
        assertEquals(Money.inr(70),service.reconcile(1L).evidencedPaid());assertEquals(AwardStatus.DISBURSED,award.status());
        service.reconcile(1L);verify(events,times(1)).publishEvent(any(AwardDisbursedEvent.class));
        verify(evidence,times(2)).require(2L,5L,1,"c".repeat(64),false);
    }
}
