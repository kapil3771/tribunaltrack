package com.tribunaltrack.compensation.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.caseregistry.domain.vo.CaseStatus;
import com.tribunaltrack.compensation.api.dto.ReviewAwardRequest;
import com.tribunaltrack.compensation.api.dto.ReviseAwardRequest;
import com.tribunaltrack.compensation.domain.event.AwardPassedEvent;
import com.tribunaltrack.compensation.domain.model.*;
import com.tribunaltrack.compensation.domain.repository.*;
import com.tribunaltrack.compensation.domain.repository.AwardWorkspaceRecords.*;
import com.tribunaltrack.compensation.domain.vo.*;
import com.tribunaltrack.shared.exception.*;
import com.tribunaltrack.shared.vo.Money;
import com.tribunaltrack.workflow.api.AwardGateApi;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AwardService {
    private final AwardRepository awards;
    private final CompensationComputationRepository computations;
    private final ApplicationEventPublisher events;
    private final AwardGateApi gate;
    private final CaseAccessService access;
    private final CompensationAuthorization authorization;
    private final AwardWorkspaceRecords records;
    private final InjuryScenarioService scenarios;
    private final CompensationEvidenceService evidence;
    public AwardService(AwardRepository awards, CompensationComputationRepository computations,
            ApplicationEventPublisher events, AwardGateApi gate, CaseAccessService access,
            CompensationAuthorization authorization, AwardWorkspaceRecords records,
            InjuryScenarioService scenarios, CompensationEvidenceService evidence) {
        this.awards=awards; this.computations=computations; this.events=events; this.gate=gate;
        this.access=access; this.authorization=authorization; this.records=records;
        this.scenarios=scenarios; this.evidence=evidence;
    }
    @Transactional
    public Award create(Long caseId, Long computationId, AwardBasis basis, String reasons) {
        access.requireCaseForUpdate(caseId);
        var actor=authorization.require("AWARD_CREATE");
        gate.validateAward(caseId);
        if (awards.findByCaseId(caseId).isPresent()) throw new ValidationException("An award already exists; revise its draft");
        var c=requireComputation(caseId,computationId);
        requireReasons(reasons);
        var saved=awards.save(Award.draft(caseId,computationId,basis,c.total(),reasons.trim()).draftedBy(actor.userId()));
        appendDraft(saved,actor.userId());
        return saved;
    }
    @Transactional
    public Award revise(Long id, ReviseAwardRequest request) {
        var a=lock(id); var actor=authorization.require("AWARD_CREATE");
        requireRevision(a,request.expectedDraftRevision()); gate.validateAward(a.caseId());
        var c=requireComputation(a.caseId(),request.computationId()); requireReasons(request.reasons());
        // Capture a pre-existing draft before changing it; no legacy draft is discarded.
        if (records.drafts(id).isEmpty()) appendDraft(a,actor.userId());
        a.reviseDraft(c.id(),request.basis(),c.total(),request.reasons().trim(),actor.userId());
        var saved=awards.save(a); appendDraft(saved,actor.userId()); return saved;
    }
    @Transactional
    public Review review(Long id, ReviewAwardRequest request) {
        var a=lock(id); var actor=authorization.requireTribunal("AWARD_FINALIZE");
        requireRevision(a,request.expectedDraftRevision()); gate.validateAward(a.caseId());
        boolean approved="APPROVE".equals(request.decision());
        if (!approved && !"CHANGES_REQUESTED".equals(request.decision())) throw new ValidationException("Select a review decision");
        if (request.reviewNote()==null || request.reviewNote().isBlank()
                || request.assumptionsDecision()==null || request.assumptionsDecision().isBlank())
            throw new ValidationException("Record the review and explicit assumptions decision");
        String hash=null;
        if (approved) {
            requireAwardStage(a);
            scenarios.requireFinalizable(requireComputation(a.caseId(),a.computationId()));
            if (request.interestAmount()==null || request.interestAmount().signum()<0 || request.interestAmount().scale()>2
                    || request.interestExplanation()==null || request.interestExplanation().isBlank())
                throw new ValidationException("Record the order-entered interest amount and its basis, including an explicit zero decision");
            hash=evidence.require(a.caseId(),request.orderDocumentId(),request.orderVersionNumber(),null,true).contentHash().value();
        }
        return records.appendReview(new Review(null,id,a.draftRevision(),a.computationId(),request.decision(),
                request.reviewNote().trim(),request.assumptionsDecision().trim(),request.interestAmount(),request.interestExplanation(),
                request.orderDocumentId(),request.orderVersionNumber(),hash,actor.userId(),null));
    }
    @Transactional
    public Award finalize(Long id, Long user, LocalDate date, Money interest, Integer revision, Long reviewId) {
        var a=lock(id); var actor=authorization.requireTribunal("AWARD_FINALIZE");
        if (!actor.userId().equals(user)) throw new AuthorizationException("Finalizer must be the current account");
        requireRevision(a,revision); gate.validateAward(a.caseId()); requireAwardStage(a);
        var c=requireComputation(a.caseId(),a.computationId()); scenarios.requireFinalizable(c);
        var reviews=records.reviews(id);
        var review=reviews.isEmpty()?null:reviews.get(reviews.size()-1);
        if (review==null || !review.id().equals(reviewId) || !"APPROVE".equals(review.decision())
                || review.draftRevision()!=a.draftRevision() || !review.computationId().equals(a.computationId()))
            throw new ValidationException("The current draft needs an approved, current recorded review");
        if (interest==null || !interest.equals(Money.inr(review.interestAmount())))
            throw new ValidationException("Final interest must equal the reviewed operative-order amount");
        evidence.require(a.caseId(),review.orderDocumentId(),review.orderVersionNumber(),review.orderContentHash(),true);
        a.finalizeAward(actor.userId(),date,interest);
        computations.save(c.finalizeComputation());
        var saved=awards.save(a);
        events.publishEvent(new AwardPassedEvent(saved.id(),saved.caseId(),saved.basis(),saved.awardedAmount()));
        return saved;
    }
    /** Old callers cannot bypass recorded review by using the former service signature. */
    @Transactional
    public Award finalize(Long id, Long user, LocalDate date, Money interest) {
        access.requireCase(require(id).caseId());
        throw new ValidationException("Reopen the award and submit its current review and draft revision");
    }
    @Transactional(readOnly=true) public Award get(Long id) { var a=require(id); access.requireCase(a.caseId()); return a; }
    @Transactional(readOnly=true) public List<Award> list(Long caseId) { access.requireCase(caseId); return awards.findByCaseId(caseId).stream().toList(); }
    @Transactional(readOnly=true) public List<Review> reviews(Long id) { get(id); return records.reviews(id); }
    @Transactional(readOnly=true) public List<Draft> drafts(Long id) { get(id); return records.drafts(id); }
    private Award require(Long id) { return awards.findById(id).orElseThrow(() -> ResourceNotFoundException.of("Award",id)); }
    private Award lock(Long id) {
        var existing=require(id); access.requireCaseForUpdate(existing.caseId());
        return awards.findByIdForUpdate(id).orElseThrow(() -> ResourceNotFoundException.of("Award",id));
    }
    private CompensationComputation requireComputation(Long caseId,Long id) {
        var c=computations.findById(id).orElseThrow(() -> ResourceNotFoundException.of("CompensationComputation",id));
        if (!c.caseId().equals(caseId)) throw new ValidationException("Computation does not belong to case");
        if (c.finalized()) throw new ValidationException("Computation is already finalized");
        return c;
    }
    private void requireAwardStage(Award a) {
        var status=access.requireCase(a.caseId()).status();
        if (a.basis()==AwardBasis.CONSENT ? status!=CaseStatus.CONSENT_AWARD : status!=CaseStatus.INQUIRY)
            throw new ValidationException("Follow the existing consent or inquiry route before award approval");
    }
    private static void requireRevision(Award a,Integer revision) {
        if (a.status()!=AwardStatus.DRAFT) throw new ValidationException("Finalized awards are locked");
        if (revision==null || revision!=a.draftRevision()) throw new ValidationException("Draft changed; reload before continuing");
    }
    private static void requireReasons(String reasons) {
        if (reasons==null || reasons.isBlank() || reasons.length()>32000) throw new ValidationException("Record reasons up to 32000 characters");
    }
    private void appendDraft(Award a,Long user) {
        records.appendDraft(new Draft(null,a.id(),a.draftRevision(),a.computationId(),a.basis().name(),
                a.awardedAmount().amount(),a.reasons()==null?"Legacy draft: reasons not recorded":a.reasons(),user,null));
    }
}
