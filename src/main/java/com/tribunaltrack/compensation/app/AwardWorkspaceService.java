package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.*;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.compensation.api.dto.*;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.*;
import com.tribunaltrack.documents.app.DocumentRetrievalService;
import com.tribunaltrack.documents.domain.repository.DocumentVersionRepository;
import com.tribunaltrack.documents.domain.vo.DocumentStatus;
import com.tribunaltrack.postaward.api.dto.ObligationResponse;
import com.tribunaltrack.postaward.app.PostAwardObligationService;
import com.tribunaltrack.procedural.domain.repository.ReasonedOrderRepository;
import com.tribunaltrack.procedural.domain.vo.OrderType;
import com.tribunaltrack.procedural.domain.vo.OrderStatus;
import com.tribunaltrack.shared.vo.Money;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Composes existing case, finance and compliance records. No financial state is inferred from UI activity. */
@Service
public class AwardWorkspaceService {
    public record Option(Long id,String label) {}
    public record EvidenceOption(Long documentId,int versionNumber,String title,String category,String contentHash,boolean operativeAward) {}
    public record Context(String natureOfAccident,String caseStatus,String firNumber,List<Option> claimants,
            List<EvidenceOption> evidence,List<String> heads,List<String> blockers) {}
    public record Allocation(Long claimantPersonId,String claimantName,BigDecimal released,BigDecimal protectedAmount) {}
    public record Finance(BigDecimal principal,BigDecimal orderInterest,BigDecimal payable,BigDecimal deposited,
            String depositStatus,BigDecimal allocated,BigDecimal released,BigDecimal protectedAmount,
            BigDecimal protectionConfigured,BigDecimal protectedInstrumentRecorded,BigDecimal reportedPaid,
            BigDecimal evidencedPaid,BigDecimal remainingRelease,List<Allocation> allocations,
            List<PaymentDtos.PaymentResponse> payments,List<AwardWorkspaceRecords.DepositEntry> depositEntries,
            List<ObligationResponse> obligations,List<String> blockers) {}
    private final CaseAccessService access;
    private final CompensationAuthorization authorization;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholders;
    private final DocumentRetrievalService documents;
    private final DocumentVersionRepository versions;
    private final ReasonedOrderRepository orders;
    private final AwardRepository awards;
    private final AwardDepositRepository deposits;
    private final ClaimantAllocationRepository allocations;
    private final MacadSchemeRepository schemes;
    private final MacadInstrumentRepository instruments;
    private final PaymentEvidenceService payments;
    private final PostAwardObligationService obligations;
    private final AwardWorkspaceRecords records;
    private final CompensationEvidenceService evidence;
    public AwardWorkspaceService(CaseAccessService access,CompensationAuthorization authorization,PersonRepository persons,
            CaseStakeholderRepository stakeholders,DocumentRetrievalService documents,DocumentVersionRepository versions,
            ReasonedOrderRepository orders,AwardRepository awards,AwardDepositRepository deposits,
            ClaimantAllocationRepository allocations,MacadSchemeRepository schemes,MacadInstrumentRepository instruments,
            PaymentEvidenceService payments,PostAwardObligationService obligations,AwardWorkspaceRecords records,
            CompensationEvidenceService evidence) {
        this.access=access;this.authorization=authorization;this.persons=persons;this.stakeholders=stakeholders;
        this.documents=documents;this.versions=versions;this.orders=orders;this.awards=awards;this.deposits=deposits;
        this.allocations=allocations;this.schemes=schemes;this.instruments=instruments;this.payments=payments;
        this.obligations=obligations;this.records=records;
        this.evidence=evidence;
    }
    @Transactional(readOnly=true)
    public Context context(Long caseId) {
        authorization.require("COMPENSATION_READ");
        authorization.require("DOCUMENT_READ");
        authorization.require("ORDER_READ");
        var entity=access.requireCase(caseId); // Preserve the existing compensation staff/creator scope.
        var roles=stakeholders.findByCaseId(caseId);
        var claimants=persons.findByCaseId(caseId).stream().filter(p -> p.verificationStatus()==VerificationStatus.VERIFIED)
                .filter(p -> roles.stream().anyMatch(s -> p.id().equals(s.personId())
                    && (s.role()==StakeholderRole.CLAIMANT || s.role()==StakeholderRole.VICTIM)))
                .map(p -> new Option(p.id(),p.name().value())).toList();
        var operative=orders.findByCaseId(caseId).stream().filter(o -> o.orderType()==OrderType.AWARD
                && o.status()==OrderStatus.CERTIFIED_COPY_ISSUED).map(o -> o.certifiedCopyDocumentId()).toList();
        List<EvidenceOption> source=new ArrayList<>();
        documents.list(caseId).stream().filter(d -> d.status()==DocumentStatus.AVAILABLE).forEach(d ->
            versions.findByDocumentId(d.id()).forEach(v -> source.add(new EvidenceOption(d.id(),v.versionNumber(),
                    d.title(),d.category().name(),v.contentHash().value(),operative.contains(d.id())))));
        List<String> blockers=new ArrayList<>();
        if (!"INJURY".equals(entity.natureOfAccident().name())) blockers.add("This workspace supports the adult injury path");
        if (claimants.isEmpty()) blockers.add("Register and verify an injured claimant before creating a scenario");
        if (source.stream().noneMatch(EvidenceOption::operativeAward))
            blockers.add("Approval needs the uploaded certified copy of a recorded AWARD order in Tribunal proceedings");
        return new Context(entity.natureOfAccident().name(),entity.status().name(),entity.fir().firNumber(),claimants,
                source,InjuryScenarioService.HEADS.stream().map(Enum::name).sorted().toList(),blockers);
    }
    @Transactional(readOnly=true)
    public Finance finance(Long awardId) {
        authorization.require("AWARD_READ");
        authorization.require("POST_AWARD_OBLIGATION_READ");
        authorization.require("DOCUMENT_READ");
        var award=awards.findById(awardId).orElseThrow(() -> com.tribunaltrack.shared.exception.ResourceNotFoundException.of("Award",awardId));
        access.requireCase(award.caseId());
        var lines=allocations.findByAwardId(awardId);
        Money released=lines.stream().map(ClaimantAllocation::releasedAmount).reduce(Money.zero(),Money::add);
        Money protectedAmount=lines.stream().map(ClaimantAllocation::protectedAmount).reduce(Money.zero(),Money::add);
        Money configured=schemes.findByAwardId(awardId).map(MacadScheme::protectedAmount).orElse(Money.zero());
        Money recordedInstrument=instruments.findByAwardId(awardId).stream().map(MacadInstrument::principalAmount).reduce(Money.zero(),Money::add);
        var recorded=payments.listByAward(awardId);
        Money reportedPaid=recorded.stream().map(DisbursementPayment::amount).reduce(Money.zero(),Money::add);
        List<String> unavailableEvidence=new ArrayList<>();
        var validEvidence=recorded.stream().filter(p -> p.evidence()!=null).filter(p -> {
            try { evidence.require(award.caseId(),p.evidence().documentId(),p.evidence().versionNumber(),p.evidence().contentHash(),false);return true; }
            catch (com.tribunaltrack.shared.exception.ValidationException | com.tribunaltrack.shared.exception.ResourceNotFoundException
                    | com.tribunaltrack.shared.exception.AuthorizationException unavailable) {
                unavailableEvidence.add("Payment #"+p.id()+" has linked evidence that is currently unavailable; review its recorded source");return false;
            }
        }).toList();
        Money evidencedPaid=validEvidence.stream().filter(p -> lines.stream()
                .anyMatch(a -> a.claimantPersonId().equals(p.recipientPersonId())))
                .map(DisbursementPayment::amount).reduce(Money.zero(),Money::add);
        var deposit=deposits.findByAwardId(awardId);
        Money deposited=deposit.map(AwardDeposit::amount).orElse(Money.zero());
        List<String> blockers=new ArrayList<>();
        blockers.addAll(unavailableEvidence);
        if (!deposited.equals(award.payableAmount())) blockers.add("Deposit does not yet equal principal plus recorded order interest");
        if (lines.isEmpty()) blockers.add("Allocations have not been recorded");
        else if (!released.add(protectedAmount).equals(award.payableAmount())) blockers.add("Allocated total differs from principal plus recorded order interest");
        if (evidencedPaid.amount().compareTo(released.amount())<0) blockers.add("Released allocation still lacks complete uploaded payment evidence");
        if (!protectedAmount.equals(recordedInstrument)) blockers.add("Protected allocation and recorded instrument totals differ");
        if (!protectedAmount.equals(configured)) blockers.add("Protected allocation differs from the recorded protection direction");
        if (evidencedPaid.amount().compareTo(released.amount())>0) blockers.add("Uploaded payment evidence exceeds the released allocation; review reconciliation");
        if (recorded.stream().anyMatch(p -> p.evidence()==null)) blockers.add("Some reported payments have no uploaded evidence; they do not prove disbursement");
        return new Finance(award.awardedAmount().amount(),award.interest().amount(),award.payableAmount().amount(),deposited.amount(),
                deposit.map(d -> d.status().name()).orElse("NOT_RECORDED"),released.add(protectedAmount).amount(),released.amount(),
                protectedAmount.amount(),configured.amount(),recordedInstrument.amount(),reportedPaid.amount(),evidencedPaid.amount(),
                released.subtract(evidencedPaid).amount(),lines.stream().map(a -> new Allocation(a.claimantPersonId(),
                    persons.findById(a.claimantPersonId()).map(p -> p.name().value()).orElse("UNKNOWN"),
                    a.releasedAmount().amount(),a.protectedAmount().amount())).toList(),recorded.stream().map(PaymentDtos.PaymentResponse::from).toList(),
                records.deposits(awardId),obligations.listByAward(awardId).stream().map(ObligationResponse::from).toList(),blockers);
    }
}
