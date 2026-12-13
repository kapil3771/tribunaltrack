package com.tribunaltrack.compensation.app;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.domain.model.Case;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.CaseRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.FirIdentifier;
import com.tribunaltrack.caseregistry.domain.vo.NatureOfAccident;
import com.tribunaltrack.caseregistry.domain.vo.PersonName;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.compensation.domain.repository.ClaimantAllocationRepository;
import com.tribunaltrack.compensation.domain.repository.CompensationComputationRepository;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.identity.app.UserAdminService;
import com.tribunaltrack.identity.domain.repository.UserRepository;
import com.tribunaltrack.identity.domain.vo.Username;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.support.PostgresIntegrationTest;
import com.tribunaltrack.support.TestPrincipals;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Patch F — financial lifecycle integrity against real PostgreSQL/Flyway: deposit
 * accumulation, allocation gating, claimant/case consistency, disbursed-award
 * derivation, the V15 duplicate-allocation constraint, and concurrent
 * allocation serialisation through the pessimistic award lock.
 */
class FinancialLifecycleIT extends PostgresIntegrationTest {

    private static final String USER = "fin.it";
    private static final String PASSWORD = "fin-it-password-1";

    @Autowired private AwardRepository awards;
    @Autowired private ClaimantAllocationRepository allocations;
    @Autowired private CompensationComputationRepository computations;
    @Autowired private CaseRepository cases;
    @Autowired private PersonRepository persons;
    @Autowired private com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository stakeholders;
    @Autowired private DisbursementService disbursement;
    @Autowired private UserAdminService userAdminService;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbc;

    private long userId;

    @BeforeEach
    void seed() {
        TestPrincipals.authenticate(USER, "IO");
        if (userAdminService.listUsers().stream().noneMatch(u -> u.username().value().equals(USER))) {
            userAdminService.provision(USER, PASSWORD, "Finance IT", USER + "@example.test", "IO");
        }
        userId = userRepository.findByUsername(Username.of(USER)).orElseThrow().id();
    }

    @AfterEach
    void tearDown() {
        TestPrincipals.clear();
    }

    private long newCase() {
        return cases.save(Case.register(
                FirIdentifier.of("FIN/" + UUID.randomUUID().toString().substring(0, 8), LocalDate.now(),
                        "FIN Police Station", null),
                LocalDate.now(), null, "NH-48", NatureOfAccident.INJURY)).id();
    }

    private long newPerson(long caseId, String name) {
        var person=Person.record(caseId, PersonName.of(name), null, null, null, null);
        person.verify(userId,java.time.Instant.now());var saved=persons.save(person);
        stakeholders.save(com.tribunaltrack.caseregistry.domain.model.CaseStakeholder.of(caseId,saved.id(),
                com.tribunaltrack.caseregistry.domain.vo.StakeholderRole.CLAIMANT));
        return saved.id();
    }

    private long newFinalizedAward(long caseId, long victimId, long amount) {
        var computation = computations.save(CompensationComputation.calculate(
                caseId, victimId, CompensationCaseType.INJURY,
                List.of(new CompensationLineItem(CompensationHead.MEDICAL_EXPENSES, Money.inr(amount)))));
        return awards.save(Award.rehydrate(null, caseId, computation.id(), AwardBasis.CONSENT,
                Money.inr(amount), AwardStatus.FINALIZED, LocalDate.now(), Money.zero(), null,
                userId, null)).id();
    }

    @Test
    void fullDepositThenAllocationPersistsPendingAwardAndBlocksDuplicates() {
        long caseId = newCase();
        long claimant = newPerson(caseId, "Claimant");
        long awardId = newFinalizedAward(caseId, claimant, 100);

        disbursement.recordDeposit(awardId, Money.inr(100), LocalDate.now(), userId);
        var saved = disbursement.allocate(awardId,
                List.of(new ClaimantAllocation(null, awardId, claimant, Money.inr(100), Money.zero())));

        assertEquals(1, saved.size());
        assertEquals(AwardStatus.DISBURSEMENT_PENDING, awards.findById(awardId).orElseThrow().status());
        assertEquals(1, allocations.findByAwardId(awardId).size());

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO claimant_allocations (award_id, claimant_person_id, released_amount, protected_amount)"
                        + " VALUES (?,?,?,?)", awardId, claimant, 100, 0))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void partialDepositDoesNotPermitAllocationAndPersistsNothing() {
        long caseId = newCase();
        long claimant = newPerson(caseId, "Claimant");
        long awardId = newFinalizedAward(caseId, claimant, 100);

        disbursement.recordDeposit(awardId, Money.inr(40), LocalDate.now(), userId);

        assertThrows(ValidationException.class, () -> disbursement.allocate(awardId,
                List.of(new ClaimantAllocation(null, awardId, claimant, Money.inr(100), Money.zero()))));
        assertEquals(AwardStatus.DEPOSIT_PENDING, awards.findById(awardId).orElseThrow().status());
        assertTrue(allocations.findByAwardId(awardId).isEmpty());

        // Topping the deposit up to the full award then permits allocation.
        disbursement.recordDeposit(awardId, Money.inr(60), LocalDate.now(), userId);
        disbursement.allocate(awardId,
                List.of(new ClaimantAllocation(null, awardId, claimant, Money.inr(100), Money.zero())));
        assertEquals(AwardStatus.DISBURSEMENT_PENDING, awards.findById(awardId).orElseThrow().status());
    }

    @Test
    void claimantFromAnotherCaseIsRejected() {
        long caseId = newCase();
        long otherCase = newCase();
        long claimant = newPerson(caseId, "Claimant");
        long foreignClaimant = newPerson(otherCase, "Foreign");
        long awardId = newFinalizedAward(caseId, claimant, 100);
        disbursement.recordDeposit(awardId, Money.inr(100), LocalDate.now(), userId);

        assertThrows(ValidationException.class, () -> disbursement.allocate(awardId,
                List.of(new ClaimantAllocation(null, awardId, foreignClaimant, Money.inr(100), Money.zero()))));
        assertTrue(allocations.findByAwardId(awardId).isEmpty());
    }

    @Test
    void concurrentAllocationsCannotDoubleSpend() throws Exception {
        long caseId = newCase();
        long claimant = newPerson(caseId, "Claimant");
        long awardId = newFinalizedAward(caseId, claimant, 100);
        disbursement.recordDeposit(awardId, Money.inr(100), LocalDate.now(), userId);

        var request = List.of(new ClaimantAllocation(null, awardId, claimant, Money.inr(100), Money.zero()));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Boolean> attempt = () -> {
            TestPrincipals.authenticate(USER, "IO");
            start.await();
            try {
                disbursement.allocate(awardId, request);
                return true;
            } catch (RuntimeException expected) {
                return false;
            }
        };
        try {
            Future<Boolean> first = pool.submit(attempt);
            Future<Boolean> second = pool.submit(attempt);
            start.countDown();
            int successes = (first.get() ? 1 : 0) + (second.get() ? 1 : 0);
            assertEquals(1, successes, "exactly one allocation must win");
        } finally {
            pool.shutdownNow();
        }
        assertEquals(AwardStatus.DISBURSEMENT_PENDING, awards.findById(awardId).orElseThrow().status());
        assertEquals(1, allocations.findByAwardId(awardId).size());
    }
}
