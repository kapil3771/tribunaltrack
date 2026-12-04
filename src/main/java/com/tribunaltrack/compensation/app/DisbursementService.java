package com.tribunaltrack.compensation.app;
import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.*;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Deposit and disbursement operations for an award (Patch F).
 *
 * <p>Invariants enforced here, all against the persisted award (locked with a
 * pessimistic write lock so concurrent calls serialise):
 * <ul>
 *   <li>deposits accumulate to principal plus explicitly recorded order interest;</li>
 *   <li>allocation (disbursement) is only permitted once the deposit is complete;</li>
 *   <li>every claimant exists and belongs to the award's case;</li>
 *   <li>allocations equal the award in total and reconcile with any configured
 *       MACAD protected amount;</li>
 *   <li>allocation leaves the award pending disbursement; only payment-evidence
 *       reconciliation can establish disbursement.</li>
 * </ul>
 */
@Service
public class DisbursementService {
    private final AwardRepository awards;
    private final AwardDepositRepository deposits;
    private final ClaimantAllocationRepository allocations;
    private final MacadSchemeRepository schemes;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholders;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;
    private AwardWorkspaceRecords records;

    @org.springframework.beans.factory.annotation.Autowired
    void workspaceRecords(AwardWorkspaceRecords records) { this.records = records; }

    public DisbursementService(AwardRepository awards, AwardDepositRepository deposits,
            ClaimantAllocationRepository allocations, MacadSchemeRepository schemes,
            PersonRepository persons, CaseStakeholderRepository stakeholders, CaseAccessService caseAccess, ApplicationEventPublisher events) {
        this.awards = awards;
        this.deposits = deposits;
        this.allocations = allocations;
        this.schemes = schemes;
        this.persons = persons;
        this.stakeholders = stakeholders;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public AwardDeposit recordDeposit(Long awardId, Money amount, LocalDate date, Long user) {
        Award award = awards.findByIdForUpdate(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        caseAccess.requireCase(award.caseId());
        if (award.status() != AwardStatus.FINALIZED && award.status() != AwardStatus.DEPOSIT_PENDING) {
            throw new ValidationException("Award is not ready for deposit");
        }
        if (date == null) {
            throw new ValidationException("Deposit date is required");
        }
        if (amount == null || amount.amount().signum() <= 0) {
            throw new ValidationException("Deposit amount must be positive");
        }
        Optional<AwardDeposit> existing = deposits.findByAwardId(awardId);
        if (existing.isPresent() && existing.get().status() == DepositStatus.COMPLETE) {
            throw new ValidationException("Award deposit is already complete");
        }
        Money total = existing.map(AwardDeposit::amount).orElse(Money.zero()).add(amount);
        if (total.amount().compareTo(award.payableAmount().amount()) > 0) {
            throw new ValidationException("Deposit exceeds principal plus order-entered interest");
        }
        DepositStatus status = total.equals(award.payableAmount())
                ? DepositStatus.COMPLETE : DepositStatus.PARTIAL;
        if (award.status() == AwardStatus.FINALIZED) {
            award.markDepositPending();
            awards.save(award);
        }
        AwardDeposit deposit = existing
                .map(previous -> new AwardDeposit(
                        previous.id(), awardId, total, date, status, user))
                .orElseGet(() -> new AwardDeposit(null, awardId, total, date, status, user));
        AwardDeposit saved = deposits.save(deposit);
        if (records != null) records.appendDeposit(new AwardWorkspaceRecords.DepositEntry(
                null,awardId,amount.amount(),date,user,null));
        return saved;
    }

    @Transactional
    public List<ClaimantAllocation> allocate(Long awardId, List<ClaimantAllocation> requested) {
        var original = awards.findById(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        // Share the registry lock with claimant correction/re-verification before locking the award.
        caseAccess.requireCaseForUpdate(original.caseId());
        Award award = awards.findByIdForUpdate(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        caseAccess.requireCase(award.caseId());
        if (award.status() != AwardStatus.DEPOSIT_PENDING) {
            throw new ValidationException("Deposit must be complete before disbursement");
        }
        AwardDeposit deposit = deposits.findByAwardId(awardId)
                .orElseThrow(() -> new ValidationException("Deposit must be complete before disbursement"));
        if (deposit.status() != DepositStatus.COMPLETE || !deposit.amount().equals(award.payableAmount())) {
            throw new ValidationException("Deposit must be complete before disbursement");
        }
        if (requested == null || requested.isEmpty()) {
            throw new ValidationException("At least one allocation is required");
        }

        Set<Long> claimants = new HashSet<>();
        Money releasedTotal = Money.zero();
        Money protectedTotal = Money.zero();
        for (ClaimantAllocation allocation : requested) {
            if (allocation.awardId() != null && !allocation.awardId().equals(awardId)) {
                throw new ValidationException("Allocation does not belong to this award");
            }
            if (!claimants.add(allocation.claimantPersonId())) {
                throw new ValidationException("Duplicate claimant allocation");
            }
            Person claimant = persons.findById(allocation.claimantPersonId())
                    .orElseThrow(() -> ResourceNotFoundException.of("Person", allocation.claimantPersonId()));
            if (!claimant.caseId().equals(award.caseId())) {
                throw new ValidationException("Claimant does not belong to the award's case");
            }
            if (claimant.verificationStatus() != VerificationStatus.VERIFIED
                    || !(stakeholders.exists(award.caseId(),claimant.id(),StakeholderRole.CLAIMANT)
                         || stakeholders.exists(award.caseId(),claimant.id(),StakeholderRole.VICTIM)))
                throw new ValidationException("Allocation requires a currently verified case claimant");
            releasedTotal = releasedTotal.add(allocation.releasedAmount());
            protectedTotal = protectedTotal.add(allocation.protectedAmount());
        }
        if (!releasedTotal.add(protectedTotal).equals(award.payableAmount())) {
            throw new ValidationException("Allocations must equal principal plus order-entered interest");
        }
        Money expectedProtected = schemes.findByAwardId(awardId)
                .map(MacadScheme::protectedAmount).orElse(Money.zero());
        if (!protectedTotal.equals(expectedProtected)) {
            throw new ValidationException("Protected allocations must equal the configured MACAD amount");
        }

        List<ClaimantAllocation> saved = requested.stream()
                .map(allocation -> allocations.save(new ClaimantAllocation(null, awardId,
                        allocation.claimantPersonId(), allocation.releasedAmount(),
                        allocation.protectedAmount())))
                .toList();
        award.markDisbursementPending();
        awards.save(award);
        return saved;
    }
}
