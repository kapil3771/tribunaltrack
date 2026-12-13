package com.tribunaltrack.compensation.app;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.model.AwardRegisterEntry;
import com.tribunaltrack.compensation.domain.model.ClaimantAllocation;
import com.tribunaltrack.compensation.domain.model.CompensationComputation;
import com.tribunaltrack.compensation.domain.repository.AwardDepositRepository;
import com.tribunaltrack.compensation.domain.repository.AwardRegisterEntryRepository;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.compensation.domain.repository.ClaimantAllocationRepository;
import com.tribunaltrack.compensation.domain.repository.CompensationComputationRepository;
import com.tribunaltrack.compensation.domain.repository.MacadSchemeRepository;
import com.tribunaltrack.compensation.domain.vo.AwardBasis;
import com.tribunaltrack.compensation.domain.vo.AwardStatus;
import com.tribunaltrack.compensation.domain.vo.CompensationCaseType;
import com.tribunaltrack.shared.exception.AuthorizationException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.support.TestPrincipals;
import com.tribunaltrack.workflow.api.AwardGateApi;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Record-scoped access tests for Compensation &amp; Award endpoints
 * (TT-CRIT-002 follow-up): award/deposit/allocation/register operations must be
 * authorized against the persisted owning case, not caller-supplied ids.
 */
class CompensationAccessTest {

    private static final Long CASE_1 = 1L;
    private static final Long CASE_2 = 2L;

    private CaseAccessService caseAccess;
    private AwardRepository awards;
    private AwardDepositRepository deposits;
    private ClaimantAllocationRepository allocations;
    private MacadSchemeRepository schemes;
    private AwardRegisterEntryRepository entries;
    private CompensationComputationRepository computations;
    private AwardGateApi gate;
    private Award awardOfCase1;

    @BeforeEach
    void setUp() {
        CaseRepository cases = mock(CaseRepository.class);
        when(cases.findById(CASE_1)).thenReturn(Optional.of(caseOwnedBy(CASE_1, "bob")));
        when(cases.findById(CASE_2)).thenReturn(Optional.of(caseOwnedBy(CASE_2, "carol")));
        when(cases.findByIdForUpdate(CASE_1)).thenReturn(Optional.of(caseOwnedBy(CASE_1, "bob")));
        when(cases.findByIdForUpdate(CASE_2)).thenReturn(Optional.of(caseOwnedBy(CASE_2, "carol")));
        caseAccess = new CaseAccessService(cases);

        awardOfCase1 = Award.rehydrate(
                10L, CASE_1, 100L, AwardBasis.CONSENT, Money.inr(1000), AwardStatus.FINALIZED,
                LocalDate.now(), Money.zero(), null, 1L, null);
        Award awardOfCase2 = Award.rehydrate(
                20L, CASE_2, 200L, AwardBasis.CONSENT, Money.inr(500), AwardStatus.FINALIZED,
                LocalDate.now(), Money.zero(), null, 1L, null);

        awards = mock(AwardRepository.class);
        when(awards.findById(10L)).thenReturn(Optional.of(awardOfCase1));
        when(awards.findById(20L)).thenReturn(Optional.of(awardOfCase2));
        when(awards.findByIdForUpdate(10L)).thenReturn(Optional.of(awardOfCase1));
        when(awards.findByIdForUpdate(20L)).thenReturn(Optional.of(awardOfCase2));
        when(awards.findByCaseId(CASE_1)).thenReturn(Optional.of(awardOfCase1));
        when(awards.save(any())).thenAnswer(inv -> inv.getArgument(0));

        deposits = mock(AwardDepositRepository.class);
        allocations = mock(ClaimantAllocationRepository.class);
        schemes = mock(MacadSchemeRepository.class);
        entries = mock(AwardRegisterEntryRepository.class);
        computations = mock(CompensationComputationRepository.class);
        gate = mock(AwardGateApi.class);
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private Case caseOwnedBy(Long id, String owner) {
        return Case.rehydrate(
                id, FirIdentifier.of("FIR-" + id, LocalDate.now(), "PS-" + id, null),
                LocalDate.now(), null, null, null, CaseStatus.REGISTERED, owner);
    }

    private AwardService awardService() {
        var authorization = mock(CompensationAuthorization.class);
        when(authorization.require("AWARD_CREATE")).thenReturn(
                new com.tribunaltrack.identity.app.port.AuthenticatedPrincipal(1L, "bob", "IO", java.util.Set.of("AWARD_CREATE")));
        return new AwardService(awards, computations, mock(ApplicationEventPublisher.class), gate, caseAccess,
                authorization, mock(com.tribunaltrack.compensation.domain.repository.AwardWorkspaceRecords.class),
                mock(InjuryScenarioService.class), mock(CompensationEvidenceService.class));
    }

    private CompensationService compensationService() {
        return new CompensationService(
                computations, new DeathCompensationCalculator(), new InjuryCompensationCalculator(),
                mock(ApplicationEventPublisher.class), caseAccess, mock(PersonRepository.class));
    }

    private DisbursementService disbursementService() {
        return new DisbursementService(awards, deposits, allocations, schemes,
                mock(PersonRepository.class), mock(com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository.class),
                caseAccess, mock(ApplicationEventPublisher.class));
    }

    private AwardProtectionService protectionService() {
        return new AwardProtectionService(schemes, awards, caseAccess);
    }

    private AwardRegisterService registerService() {
        return new AwardRegisterService(entries, awards, caseAccess);
    }

    @Test
    void ownerCanReadAwardsAndCompensations() {
        TestPrincipals.authenticate("bob", "IO");
        assertEquals(10L, awardService().get(10L).id());
        assertEquals(1, awardService().list(CASE_1).size());
        assertDoesNotThrow(() -> compensationService().list(CASE_1));
    }

    @Test
    void crossCaseReadIsDenied() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class, () -> awardService().get(10L));
        assertThrows(AuthorizationException.class, () -> awardService().list(CASE_1));
        assertThrows(AuthorizationException.class, () -> compensationService().list(CASE_1));
    }

    @Test
    void crossCaseMutationIsDenied() {
        TestPrincipals.authenticate("alice", "IO");
        assertThrows(AuthorizationException.class,
                () -> awardService().create(CASE_1, 100L, AwardBasis.CONSENT, "r"));
        assertThrows(AuthorizationException.class,
                () -> awardService().finalize(10L, 5L, LocalDate.now(), Money.zero()));
        assertThrows(AuthorizationException.class,
                () -> disbursementService().recordDeposit(10L, Money.inr(100), LocalDate.now(), 5L));
        assertThrows(AuthorizationException.class,
                () -> disbursementService().allocate(10L,
                        List.of(new ClaimantAllocation(null, 10L, 3L, Money.inr(600), Money.inr(400)))));
        assertThrows(AuthorizationException.class,
                () -> protectionService().configure(10L, Money.inr(10), "FDR", 5L));
        assertThrows(AuthorizationException.class,
                () -> registerService().register(10L, LocalDate.now(), "P1"));
    }

    @Test
    void oversightRoleCanAccessAnyCase() {
        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(10L, awardService().get(10L).id());
        assertEquals(20L, awardService().get(20L).id());
        assertDoesNotThrow(
                () -> disbursementService().recordDeposit(10L, Money.inr(100), LocalDate.now(), 5L));
    }

    @Test
    void mismatchedComputationCaseIsRejected() {
        TestPrincipals.authenticate("bob", "IO");
        CompensationComputation foreign = CompensationComputation.rehydrate(
                100L, CASE_2, 2L, CompensationCaseType.INJURY, List.of(), Money.inr(100), null, false);
        when(computations.findById(100L)).thenReturn(Optional.of(foreign));

        assertThrows(ValidationException.class,
                () -> awardService().create(CASE_1, 100L, AwardBasis.CONSENT, "r"));
    }

    @Test
    void awardRegisterListFiltersToAccessibleCases() {
        LocalDate from = LocalDate.now().minusDays(1);
        LocalDate to = LocalDate.now().plusDays(1);
        when(entries.findByEntryDateBetween(from, to)).thenReturn(List.of(
                new AwardRegisterEntry(1L, 10L, LocalDate.now(), "P1", Money.inr(1000)),
                new AwardRegisterEntry(2L, 20L, LocalDate.now(), "P2", Money.inr(500))));

        TestPrincipals.authenticate("bob", "IO");
        assertEquals(List.of(10L),
                registerService().list(from, to).stream().map(AwardRegisterEntry::awardId).toList());

        TestPrincipals.authenticate("clerk", "TRIBUNAL_CLERK");
        assertEquals(2, registerService().list(from, to).size());
    }
}
