package com.tribunaltrack.compensation.app;
import static org.junit.jupiter.api.Assertions.*; import static org.mockito.ArgumentMatchers.any; import static org.mockito.Mockito.*;
import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.compensation.domain.event.AwardDisbursedEvent;
import com.tribunaltrack.compensation.domain.model.*; import com.tribunaltrack.compensation.domain.repository.*; import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.shared.exception.ValidationException; import com.tribunaltrack.shared.vo.Money; import java.time.LocalDate; import java.util.*; import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

/** Patch F — deposit/disbursement lifecycle integrity and MACAD reconciliation. */
class DisbursementAndProtectionTest {
    private static final long CASE = 1L; private static final long AWARD = 1L;
    private final AwardRepository awards = mock(AwardRepository.class);
    private final AwardDepositRepository deposits = mock(AwardDepositRepository.class);
    private final ClaimantAllocationRepository allocations = mock(ClaimantAllocationRepository.class);
    private final MacadSchemeRepository schemes = mock(MacadSchemeRepository.class);
    private final PersonRepository persons = mock(PersonRepository.class);
    private final com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository stakeholders =
            mock(com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository.class);
    private final ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    private final DisbursementService service = new DisbursementService(
            awards, deposits, allocations, schemes, persons, stakeholders, mock(CaseAccessService.class), events);

    private Award award(AwardStatus status, long amount) {
        return Award.rehydrate(AWARD, CASE, 2L, AwardBasis.CONSENT, Money.inr(amount), status,
                LocalDate.now(), Money.zero(), null, 1L, null);
    }

    private void available(Award a) { when(awards.findByIdForUpdate(AWARD)).thenReturn(Optional.of(a));when(awards.findById(AWARD)).thenReturn(Optional.of(a)); }

    @org.junit.jupiter.api.BeforeEach
    void stubSaves() {
        when(deposits.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(schemes.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(stakeholders.exists(eq(CASE),anyLong(),eq(com.tribunaltrack.caseregistry.domain.vo.StakeholderRole.CLAIMANT))).thenReturn(true);
    }

    private Person claimant(long id, long caseId) {
        return Person.rehydrate(id, caseId, PersonName.of("Claimant " + id), null, null, null, null,
                com.tribunaltrack.caseregistry.domain.vo.VerificationStatus.VERIFIED,java.time.Instant.now(),1L);
    }

    @Test void depositCannotExceedAward() {
        available(award(AwardStatus.FINALIZED, 100));
        assertThrows(ValidationException.class,
                () -> service.recordDeposit(AWARD, Money.inr(101), LocalDate.now(), 1L));
    }

    @Test void partialDepositDoesNotCompleteAward() {
        Award a = award(AwardStatus.FINALIZED, 100);
        available(a);
        AwardDeposit deposit = service.recordDeposit(AWARD, Money.inr(40), LocalDate.now(), 1L);
        assertEquals(DepositStatus.PARTIAL, deposit.status());
        assertEquals(Money.inr(40), deposit.amount());
        assertEquals(AwardStatus.DEPOSIT_PENDING, a.status());
    }

    @Test void partialDepositsAccumulateToComplete() {
        Award a = award(AwardStatus.DEPOSIT_PENDING, 100);
        available(a);
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(40), LocalDate.now(), DepositStatus.PARTIAL, 1L)));

        AwardDeposit deposit = service.recordDeposit(AWARD, Money.inr(60), LocalDate.now(), 1L);
        assertEquals(DepositStatus.COMPLETE, deposit.status());
        assertEquals(Money.inr(100), deposit.amount());
        assertEquals(9L, deposit.id());
    }

    @Test void repeatedDepositOnCompleteAwardIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        assertThrows(ValidationException.class,
                () -> service.recordDeposit(AWARD, Money.inr(1), LocalDate.now(), 1L));
    }

    @Test void allocationBeforeCompleteDepositIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(40), LocalDate.now(), DepositStatus.PARTIAL, 1L)));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(100), Money.zero()))));
        verify(allocations, never()).save(any());
    }

    @Test void allocationWithoutAnyDepositIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(100), Money.zero()))));
    }

    @Test void allocationsMustEqualAward() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        when(persons.findById(3L)).thenReturn(Optional.of(claimant(3L, CASE)));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(90), Money.zero()))));
    }

    @Test void claimantFromAnotherCaseIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        when(persons.findById(3L)).thenReturn(Optional.of(claimant(3L, 99L)));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(100), Money.zero()))));
        verify(allocations, never()).save(any());
    }

    @Test void unknownClaimantIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        when(persons.findById(3L)).thenReturn(Optional.empty());
        assertThrows(com.tribunaltrack.shared.exception.ResourceNotFoundException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(100), Money.zero()))));
    }

    @Test void allocationForAnotherAwardIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, 77L, 3L, Money.inr(100), Money.zero()))));
    }

    @Test void duplicateClaimantAllocationIsRejected() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        when(persons.findById(3L)).thenReturn(Optional.of(claimant(3L, CASE)));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD, List.of(
                new ClaimantAllocation(null, AWARD, 3L, Money.inr(50), Money.zero()),
                new ClaimantAllocation(null, AWARD, 3L, Money.inr(50), Money.zero()))));
    }

    @Test void protectedAllocationsMustMatchMacadConfiguredAmount() {
        available(award(AwardStatus.DEPOSIT_PENDING, 100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        when(persons.findById(3L)).thenReturn(Optional.of(claimant(3L, CASE)));
        when(schemes.findByAwardId(AWARD)).thenReturn(Optional.of(
                new MacadScheme(4L, AWARD, Money.inr(60), "FDR", 1L)));
        assertThrows(ValidationException.class, () -> service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(50), Money.inr(50)))));
    }

    @Test void successfulAllocationRemainsPendingUntilPaymentEvidenceReconciliation() {
        Award a = award(AwardStatus.DEPOSIT_PENDING, 100);
        available(a);
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(
                new AwardDeposit(9L, AWARD, Money.inr(100), LocalDate.now(), DepositStatus.COMPLETE, 1L)));
        when(persons.findById(3L)).thenReturn(Optional.of(claimant(3L, CASE)));
        when(schemes.findByAwardId(AWARD)).thenReturn(Optional.of(
                new MacadScheme(4L, AWARD, Money.inr(40), "FDR", 1L)));
        when(allocations.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var saved = service.allocate(AWARD,
                List.of(new ClaimantAllocation(null, AWARD, 3L, Money.inr(60), Money.inr(40))));

        assertEquals(1, saved.size());
        assertEquals(AwardStatus.DISBURSEMENT_PENDING, a.status());
        verify(events, never()).publishEvent(any(AwardDisbursedEvent.class));
    }

    @Test void macadCannotExceedAward() {
        when(awards.findByIdForUpdate(AWARD)).thenReturn(Optional.of(award(AwardStatus.FINALIZED, 100)));
        var service = new AwardProtectionService(schemes, awards, mock(CaseAccessService.class));
        assertThrows(ValidationException.class, () -> service.configure(AWARD, Money.inr(101), "FDR", 1L));
    }

    @Test void protectionCannotBeConfiguredAfterDisbursement() {
        when(awards.findByIdForUpdate(AWARD)).thenReturn(Optional.of(award(AwardStatus.DISBURSED, 100)));
        var service = new AwardProtectionService(schemes, awards, mock(CaseAccessService.class));
        assertThrows(ValidationException.class, () -> service.configure(AWARD, Money.inr(10), "FDR", 1L));
    }

    @Test void allocationRechecksTheCurrentClaimantRole() {
        available(award(AwardStatus.DEPOSIT_PENDING,100));
        when(deposits.findByAwardId(AWARD)).thenReturn(Optional.of(new AwardDeposit(9L,AWARD,Money.inr(100),LocalDate.now(),DepositStatus.COMPLETE,1L)));
        when(persons.findById(3L)).thenReturn(Optional.of(claimant(3L,CASE)));
        when(stakeholders.exists(CASE,3L,com.tribunaltrack.caseregistry.domain.vo.StakeholderRole.CLAIMANT)).thenReturn(false);
        assertThrows(ValidationException.class,()->service.allocate(AWARD,List.of(new ClaimantAllocation(null,AWARD,3L,Money.inr(100),Money.zero()))));
        verify(allocations,never()).save(any());
    }
}
