package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.model.Person;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.compensation.domain.event.DisbursementPaymentRecordedEvent;
import com.tribunaltrack.compensation.domain.event.DisbursementReconciledEvent;
import com.tribunaltrack.compensation.domain.event.AwardDisbursedEvent;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.model.ClaimantAllocation;
import com.tribunaltrack.compensation.domain.model.DisbursementPayment;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.compensation.domain.repository.ClaimantAllocationRepository;
import com.tribunaltrack.compensation.domain.repository.DisbursementPaymentRepository;
import com.tribunaltrack.compensation.domain.vo.AwardStatus;
import com.tribunaltrack.compensation.domain.vo.PaymentMethod;
import com.tribunaltrack.compensation.domain.vo.PaymentReconciliationStatus;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records and reconciles payment evidence (DISB-001, DISB-002). The application
 * never moves money: it captures what a payer reports and compares it against the
 * award's released allocations. Overpayment is rejected at record time and, as a
 * back-stop, surfaced by reconciliation.
 */
@Service
public class PaymentEvidenceService {

    private final AwardRepository awards;
    private final ClaimantAllocationRepository allocations;
    private final DisbursementPaymentRepository payments;
    private final PersonRepository persons;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;
    private CompensationEvidenceService evidence;
    private com.tribunaltrack.compensation.domain.repository.MacadInstrumentRepository instruments;
    private com.tribunaltrack.compensation.domain.repository.AwardDepositRepository deposits;

    @org.springframework.beans.factory.annotation.Autowired
    void workspaceEvidence(CompensationEvidenceService evidence,
            com.tribunaltrack.compensation.domain.repository.MacadInstrumentRepository instruments,
            com.tribunaltrack.compensation.domain.repository.AwardDepositRepository deposits) {
        this.evidence=evidence; this.instruments=instruments; this.deposits=deposits;
    }

    public PaymentEvidenceService(
            AwardRepository awards,
            ClaimantAllocationRepository allocations,
            DisbursementPaymentRepository payments,
            PersonRepository persons,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.awards = awards;
        this.allocations = allocations;
        this.payments = payments;
        this.persons = persons;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public DisbursementPayment recordPayment(
            Long awardId, Long recipientPersonId, String recipientName, Money amount, LocalDate paidOn,
            String payer, PaymentMethod method, String paymentReference, Long actor) {
        return recordPayment(awardId,recipientPersonId,recipientName,amount,paidOn,payer,method,paymentReference,actor,null,null);
    }

    @Transactional
    public DisbursementPayment recordPayment(Long awardId, Long recipientPersonId, String recipientName,
            Money amount, LocalDate paidOn, String payer, PaymentMethod method, String paymentReference,
            Long actor,Long evidenceDocumentId,Integer evidenceVersionNumber) {
        Award award = requireAwardForUpdate(awardId);
        caseAccess.requireCase(award.caseId());
        if (award.status() != AwardStatus.DISBURSEMENT_PENDING && award.status() != AwardStatus.DISBURSED) {
            throw new ValidationException("Record allocations before recording payment evidence");
        }
        if (recipientPersonId != null) {
            Person person = persons.findById(recipientPersonId)
                    .orElseThrow(() -> ResourceNotFoundException.of("Person", recipientPersonId));
            if (!person.caseId().equals(award.caseId())) {
                throw new ValidationException("Recipient does not belong to the award's case");
            }
            requireWithinReleasedAllocation(awardId, recipientPersonId, amount);
        }
        if (paymentReference != null && !paymentReference.isBlank()
                && payments.existsByAwardIdAndPaymentReference(awardId, paymentReference.trim())) {
            throw new ValidationException("A payment with reference " + paymentReference
                    + " already exists for this award");
        }
        DisbursementPayment.Evidence source=null;
        if (evidenceDocumentId!=null || evidenceVersionNumber!=null) {
            var version=evidence.require(award.caseId(),evidenceDocumentId,evidenceVersionNumber,null,false);
            source=new DisbursementPayment.Evidence(evidenceDocumentId,version.versionNumber(),version.contentHash().value());
        }
        DisbursementPayment saved = payments.save(DisbursementPayment.record(
                awardId, award.caseId(), recipientPersonId, recipientName, amount, paidOn, payer,
                method, paymentReference, actor).withEvidence(source));
        events.publishEvent(new DisbursementPaymentRecordedEvent(
                saved.id(), saved.awardId(), saved.caseId()));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<DisbursementPayment> listByAward(Long awardId) {
        Award award = requireAward(awardId);
        caseAccess.requireCaseRead(award.caseId());
        return payments.findByAwardId(awardId);
    }

    @Transactional(readOnly = true)
    public DisbursementPayment get(Long paymentId) {
        DisbursementPayment payment = payments.findById(paymentId)
                .orElseThrow(() -> ResourceNotFoundException.of("Payment", paymentId));
        caseAccess.requireCaseRead(payment.caseId());
        return payment;
    }

    @Transactional
    public ReconciliationSummary reconcile(Long awardId) {
        Award award = requireAwardForUpdate(awardId);
        caseAccess.requireCase(award.caseId());
        List<ClaimantAllocation> awardAllocations = allocations.findByAwardId(awardId);
        List<DisbursementPayment> recorded = payments.findByAwardId(awardId);

        Money expected = awardAllocations.stream()
                .map(ClaimantAllocation::releasedAmount)
                .reduce(Money.zero(), Money::add);
        Money totalPaid = recorded.stream()
                .map(DisbursementPayment::amount)
                .reduce(Money.zero(), Money::add);
        for (var payment:recorded) if (payment.evidence()!=null)
            evidence.require(award.caseId(),payment.evidence().documentId(),payment.evidence().versionNumber(),
                    payment.evidence().contentHash(),false);
        Money evidencedPaid=recorded.stream().filter(p -> p.evidence()!=null && awardAllocations.stream()
                .anyMatch(a -> a.claimantPersonId().equals(p.recipientPersonId())))
                .map(DisbursementPayment::amount).reduce(Money.zero(),Money::add);

        List<ClaimantReconciliation> perClaimant = new ArrayList<>();
        int matched = 0;
        int partial = 0;
        int overpaid = 0;
        int unmatched = 0;

        for (DisbursementPayment payment : recorded) {
            PaymentReconciliationStatus status;
            String note;
            if (payment.evidence()==null) {
                status=PaymentReconciliationStatus.UNMATCHED;
                note="Reported payment has no pinned uploaded evidence";
                unmatched++;
            } else if (payment.recipientPersonId() == null) {
                status = PaymentReconciliationStatus.UNMATCHED;
                note = "No claimant linked to this payment";
                unmatched++;
            } else {
                Optional<ClaimantAllocation> allocation = awardAllocations.stream()
                        .filter(a -> a.claimantPersonId().equals(payment.recipientPersonId()))
                        .findFirst();
                if (allocation.isEmpty()) {
                    status = PaymentReconciliationStatus.UNMATCHED;
                    note = "Recipient is not a claimant with a released allocation on this award";
                    unmatched++;
                } else {
                    Money claimantPaid = recorded.stream()
                            .filter(p -> payment.recipientPersonId().equals(p.recipientPersonId()))
                            .filter(p -> p.evidence()!=null)
                            .map(DisbursementPayment::amount)
                            .reduce(Money.zero(), Money::add);
                    int comparison = claimantPaid.amount().compareTo(allocation.get().releasedAmount().amount());
                    if (comparison == 0) {
                        status = PaymentReconciliationStatus.MATCHED;
                        note = "Paid equals released allocation";
                        matched++;
                    } else if (comparison < 0) {
                        status = PaymentReconciliationStatus.PARTIAL;
                        note = "Paid is less than the released allocation";
                        partial++;
                    } else {
                        status = PaymentReconciliationStatus.OVERPAID;
                        note = "Paid exceeds the released allocation";
                        overpaid++;
                    }
                }
            }
            payment.markReconciled(status, note);
            payments.save(payment);
        }

        for (ClaimantAllocation allocation : awardAllocations) {
            Money claimantPaid = recorded.stream()
                    .filter(p -> allocation.claimantPersonId().equals(p.recipientPersonId()))
                    .filter(p -> p.evidence()!=null)
                    .map(DisbursementPayment::amount)
                    .reduce(Money.zero(), Money::add);
            perClaimant.add(new ClaimantReconciliation(
                    allocation.claimantPersonId(), allocation.releasedAmount(), claimantPaid,
                    claimantPaid.amount().compareTo(allocation.releasedAmount().amount())));
        }

        ReconciliationSummary summary = new ReconciliationSummary(
                expected, totalPaid,evidencedPaid, recorded.size(), matched, partial, overpaid, unmatched, perClaimant);
        Money protectedTotal=awardAllocations.stream().map(ClaimantAllocation::protectedAmount).reduce(Money.zero(),Money::add);
        boolean protectedRecorded=instruments!=null
                && instruments.findByAwardId(awardId).stream().map(i -> i.principalAmount()).reduce(Money.zero(),Money::add).equals(protectedTotal);
        boolean depositComplete=deposits!=null && deposits.findByAwardId(awardId)
                .filter(d -> d.status()==com.tribunaltrack.compensation.domain.vo.DepositStatus.COMPLETE
                        && d.amount().equals(award.payableAmount())).isPresent();
        if (award.status()==AwardStatus.DISBURSEMENT_PENDING && !awardAllocations.isEmpty()
                && unmatched==0 && overpaid==0 && perClaimant.stream().allMatch(c -> c.comparison()==0)
                && expected.add(protectedTotal).equals(award.payableAmount()) && protectedRecorded && depositComplete) {
            award.markDisbursed(); awards.save(award);
            events.publishEvent(new AwardDisbursedEvent(award.id(),award.caseId()));
        }
        events.publishEvent(new DisbursementReconciledEvent(
                awardId, award.caseId(), recorded.size(), unmatched));
        return summary;
    }

    private void requireWithinReleasedAllocation(Long awardId, Long claimantPersonId, Money amount) {
        Money released = allocations.findByAwardId(awardId).stream()
                .filter(a -> a.claimantPersonId().equals(claimantPersonId))
                .map(ClaimantAllocation::releasedAmount)
                .findFirst()
                .orElseThrow(() -> new ValidationException(
                        "Claimant " + claimantPersonId + " has no released allocation on this award"));
        Money alreadyPaid = payments.findByAwardId(awardId).stream()
                .filter(p -> claimantPersonId.equals(p.recipientPersonId()))
                .map(DisbursementPayment::amount)
                .reduce(Money.zero(), Money::add);
        if (alreadyPaid.add(amount).amount().compareTo(released.amount()) > 0) {
            throw new ValidationException(
                    "Payment would exceed the claimant's released allocation of " + released);
        }
    }

    private Award requireAward(Long awardId) {
        return awards.findById(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
    }

    private Award requireAwardForUpdate(Long awardId) {
        return awards.findByIdForUpdate(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
    }

    /** Per-claimant reconciliation line. {@code comparison} is -1, 0 or +1. */
    public record ClaimantReconciliation(
            Long claimantPersonId, Money releasedAmount, Money paidAmount, int comparison) {
    }

    /** Result of a reconciliation run over an award's recorded payment evidence. */
    public record ReconciliationSummary(
            Money expectedReleased,
            Money totalPaid,
            Money evidencedPaid,
            int paymentCount,
            int matchedCount,
            int partialCount,
            int overpaidCount,
            int unmatchedCount,
            List<ClaimantReconciliation> claimants) {
    }
}
