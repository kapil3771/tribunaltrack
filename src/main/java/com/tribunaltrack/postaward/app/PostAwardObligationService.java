package com.tribunaltrack.postaward.app;

import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationRecordedEvent;
import com.tribunaltrack.postaward.domain.event.PostAwardObligationStatusChangedEvent;
import com.tribunaltrack.postaward.domain.model.PostAwardObligation;
import com.tribunaltrack.postaward.domain.repository.PostAwardObligationRepository;
import com.tribunaltrack.postaward.domain.vo.ObligationCategory;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service for persisted post-award obligations (Decision B).
 *
 * <p>Record-scope: mutations use {@link CaseAccessService#requireCase(Long)}
 * (creator/oversight), reads use {@link CaseAccessService#requireCaseRead(Long)}.
 * The RBAC permission gate lives on the controller. When an obligation names an
 * award, the award must belong to the same case; a cross-case reference is
 * hidden as a 404 rather than confirming the foreign record.
 */
@Service
public class PostAwardObligationService {

    private final PostAwardObligationRepository obligations;
    private final AwardRepository awards;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public PostAwardObligationService(
            PostAwardObligationRepository obligations,
            AwardRepository awards,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.obligations = obligations;
        this.awards = awards;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public PostAwardObligation create(
            Long caseId,
            Long awardId,
            ObligationCategory category,
            String recipient,
            LocalDate dueDate,
            String dueDateSource,
            Long actor) {
        caseAccess.requireCase(caseId);
        if (awardId != null) {
            requireAwardInCase(awardId, caseId);
        }
        PostAwardObligation saved = obligations.save(PostAwardObligation.open(
                caseId, awardId, category, recipient, dueDate, dueDateSource, actor));
        events.publishEvent(new PostAwardObligationRecordedEvent(
                saved.id(), saved.caseId(), saved.category().name()));
        return saved;
    }

    @Transactional(readOnly = true)
    public PostAwardObligation get(Long obligationId) {
        PostAwardObligation obligation = require(obligationId);
        caseAccess.requireCaseRead(obligation.caseId());
        return obligation;
    }

    @Transactional(readOnly = true)
    public List<PostAwardObligation> listByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return obligations.findByCaseId(caseId);
    }

    @Transactional(readOnly = true)
    public List<PostAwardObligation> listByAward(Long awardId) {
        Award award = awards.findById(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        caseAccess.requireCaseRead(award.caseId());
        return obligations.findByAwardId(awardId);
    }

    @Transactional
    public PostAwardObligation markSubmitted(
            Long obligationId, LocalDate submittedAt, String evidenceReference, Long actor) {
        return transition(obligationId, "SUBMITTED",
                obligation -> obligation.markSubmitted(submittedAt, evidenceReference, actor));
    }

    @Transactional
    public PostAwardObligation markCompleted(
            Long obligationId,
            LocalDate completedAt,
            String evidenceReference,
            String outcome,
            Long actor) {
        return transition(obligationId, "COMPLETED",
                obligation -> obligation.markCompleted(completedAt, evidenceReference, outcome, actor));
    }

    @Transactional
    public PostAwardObligation cancel(Long obligationId, String reason, Long actor) {
        return transition(obligationId, "CANCELLED",
                obligation -> obligation.cancel(reason, actor));
    }

    private PostAwardObligation transition(
            Long obligationId, String transition, Consumer<PostAwardObligation> change) {
        PostAwardObligation obligation = require(obligationId);
        caseAccess.requireCase(obligation.caseId());
        change.accept(obligation);
        PostAwardObligation saved = obligations.save(obligation);
        events.publishEvent(new PostAwardObligationStatusChangedEvent(
                saved.id(), saved.caseId(), transition, saved.status().name()));
        return saved;
    }

    private PostAwardObligation require(Long obligationId) {
        return obligations.findById(obligationId)
                .orElseThrow(() -> ResourceNotFoundException.of("Post-award obligation", obligationId));
    }

    private void requireAwardInCase(Long awardId, Long caseId) {
        Award award = awards.findById(awardId)
                .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
        if (!caseId.equals(award.caseId())) {
            // Hide the foreign award rather than confirming it exists on another case.
            throw ResourceNotFoundException.of("Award", awardId);
        }
    }
}
