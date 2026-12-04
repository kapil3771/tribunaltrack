package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.repository.CaseStakeholderRepository;
import com.tribunaltrack.caseregistry.domain.repository.PersonRepository;
import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.caseregistry.domain.vo.VerificationStatus;
import com.tribunaltrack.compensation.api.dto.InjuryScenarioRequest;
import com.tribunaltrack.compensation.domain.event.CompensationComputedEvent;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.CompensationComputationRepository;
import com.tribunaltrack.compensation.domain.vo.CompensationHead;
import com.tribunaltrack.shared.exception.ValidationException;
import com.tribunaltrack.shared.vo.Money;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InjuryScenarioService {
    /** Existing injury heads only. No multipliers, income formula or legal defaults are introduced. */
    public static final Set<CompensationHead> HEADS = Collections.unmodifiableSet(EnumSet.range(
            CompensationHead.TREATMENT_EXPENSES, CompensationHead.FUTURE_LIFE_LOSS));
    private final CaseAccessService access;
    private final CompensationAuthorization authorization;
    private final CompensationComputationRepository computations;
    private final PersonRepository persons;
    private final CaseStakeholderRepository stakeholders;
    private final CompensationEvidenceService evidence;
    private final InjuryCompensationCalculator calculator;
    private final ApplicationEventPublisher events;
    public InjuryScenarioService(CaseAccessService access, CompensationAuthorization authorization,
            CompensationComputationRepository computations, PersonRepository persons,
            CaseStakeholderRepository stakeholders, CompensationEvidenceService evidence,
            InjuryCompensationCalculator calculator, ApplicationEventPublisher events) {
        this.access=access; this.authorization=authorization; this.computations=computations;
        this.persons=persons; this.stakeholders=stakeholders; this.evidence=evidence;
        this.calculator=calculator; this.events=events;
    }
    @Transactional
    public CompensationComputation save(Long caseId, InjuryScenarioRequest request) {
        authorization.require("COMPENSATION_CALCULATE");
        if (request==null || request.name()==null || request.name().isBlank() || request.name().length()>120
                || request.methodNote()==null || request.methodNote().isBlank() || request.methodNote().length()>8000
                || request.victimPersonId()==null || request.inputs()==null || request.inputs().isEmpty()
                || request.inputs().size()>20)
            throw new ValidationException("Record a named scenario, claimant, calculation basis and injury heads");
        var entity=access.requireCaseForUpdate(caseId);
        if (!"INJURY".equals(entity.natureOfAccident().name()))
            throw new ValidationException("Named scenarios support the adult injury path only");
        var person=persons.findById(request.victimPersonId())
                .orElseThrow(() -> new ValidationException("Select a case claimant"));
        if (!caseId.equals(person.caseId()) || person.verificationStatus()!=VerificationStatus.VERIFIED
                || stakeholders.findByCaseId(caseId).stream().noneMatch(s -> person.id().equals(s.personId())
                    && (s.role()==StakeholderRole.CLAIMANT || s.role()==StakeholderRole.VICTIM)))
            throw new ValidationException("Select a currently verified injured claimant on this case");
        String name=request.name().trim();
        var same=computations.findByCaseId(caseId).stream()
                .filter(c -> person.id().equals(c.victimPersonId()) && c.scenario()!=null
                    && name.equalsIgnoreCase(c.scenario().name())).toList();
        var latest=same.stream().max(Comparator.comparingInt(c -> c.scenario().revision()));
        if (latest.isPresent() && !latest.get().id().equals(request.previousComputationId())
                || latest.isEmpty() && request.previousComputationId()!=null)
            throw new ValidationException("Scenario changed; reopen its latest revision before saving");
        if (latest.isPresent() && latest.get().finalized())
            throw new ValidationException("Finalized scenario is locked; use a new scenario name");
        Set<CompensationHead> seen=EnumSet.noneOf(CompensationHead.class);
        List<InjuryScenario.Input> inputs=new ArrayList<>();
        Map<CompensationHead,Money> heads=new EnumMap<>(CompensationHead.class);
        for (var input:request.inputs()) {
            if (input==null || !HEADS.contains(input.head()) || !seen.add(input.head()))
                throw new ValidationException("Select distinct supported injury heads; totals are calculated by the server");
            if (input.amount()==null || input.amount().signum()<0 || input.amount().scale()>2)
                throw new ValidationException("Head amounts must be non-negative INR with at most two decimal places");
            if (input.explanation()==null || input.explanation().isBlank() || input.explanation().length()>8000 || input.basis()==null)
                throw new ValidationException("Each amount needs its basis and explanation");
            Integer version=null; String hash=null;
            if (input.basis()==InjuryScenario.Basis.EVIDENCE_LINKED) {
                var source=evidence.require(caseId,input.documentId(),input.versionNumber(),null,false);
                version=source.versionNumber(); hash=source.contentHash().value();
            } else if (input.documentId()!=null || input.versionNumber()!=null)
                throw new ValidationException("Choose evidence-linked basis before attaching a document");
            Money amount=Money.inr(input.amount()); heads.put(input.head(),amount);
            inputs.add(new InjuryScenario.Input(input.head(),amount.amount(),input.basis(),input.explanation().trim(),
                    input.documentId(),version,hash));
        }
        if (heads.isEmpty()) throw new ValidationException("Record at least one injury head");
        var scenario=new InjuryScenario(name,latest.map(c -> c.scenario().revision()+1).orElse(1),
                request.previousComputationId(),request.methodNote().trim(),inputs);
        var saved=computations.save(calculator.calculate(caseId,person.id(),heads).withScenario(scenario));
        events.publishEvent(new CompensationComputedEvent(saved.id(),caseId,saved.caseType(),saved.total()));
        return saved;
    }
    public void requireFinalizable(CompensationComputation computation) {
        var scenario=computation.scenario();
        if (scenario==null) throw new ValidationException("Record an injury scenario with explicit evidence and assumptions before finalization");
        for (var input:scenario.inputs()) {
            if (input.basis()==InjuryScenario.Basis.MISSING_EVIDENCE)
                throw new ValidationException("Resolve missing evidence for "+input.head()+" before award approval");
            if (input.basis()==InjuryScenario.Basis.EVIDENCE_LINKED)
                evidence.require(computation.caseId(),input.documentId(),input.versionNumber(),input.contentHash(),false);
        }
        var person=persons.findById(computation.victimPersonId()).orElseThrow(() ->
                new ValidationException("The injured claimant is no longer available"));
        if (!computation.caseId().equals(person.caseId()) || person.verificationStatus()!=VerificationStatus.VERIFIED
                || stakeholders.findByCaseId(computation.caseId()).stream().noneMatch(s -> person.id().equals(s.personId())
                    && (s.role()==StakeholderRole.CLAIMANT || s.role()==StakeholderRole.VICTIM)))
            throw new ValidationException("The claimant needs a current injured-claimant role and verification before award approval");
        if (computations.findByCaseId(computation.caseId()).stream().anyMatch(c ->
                computation.victimPersonId().equals(c.victimPersonId()) && c.scenario()!=null
                && scenario.name().equalsIgnoreCase(c.scenario().name()) && c.scenario().revision()>scenario.revision()))
            throw new ValidationException("The scenario has a newer revision; revise and review the award before finalization");
    }
}
