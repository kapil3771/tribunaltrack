package com.tribunaltrack.appeal.app;

import com.tribunaltrack.appeal.domain.event.AppealFiledEvent;
import com.tribunaltrack.appeal.domain.event.AppealStatusChangedEvent;
import com.tribunaltrack.appeal.domain.model.Appeal;
import com.tribunaltrack.appeal.domain.repository.AppealRepository;
import com.tribunaltrack.appeal.domain.vo.AppellateForum;
import com.tribunaltrack.caseregistry.app.CaseAccessService;
import com.tribunaltrack.compensation.domain.model.Award;
import com.tribunaltrack.compensation.domain.repository.AwardRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import com.tribunaltrack.shared.exception.ValidationException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Appeal and stay lifecycle (APL-001). */
@Service
public class AppealService {

    private final AppealRepository appeals;
    private final AwardRepository awards;
    private final CaseAccessService caseAccess;
    private final ApplicationEventPublisher events;

    public AppealService(
            AppealRepository appeals,
            AwardRepository awards,
            CaseAccessService caseAccess,
            ApplicationEventPublisher events) {
        this.appeals = appeals;
        this.awards = awards;
        this.caseAccess = caseAccess;
        this.events = events;
    }

    @Transactional
    public Appeal file(
            Long caseId, Long awardId, AppellateForum forum, String appealNumber, LocalDate filedOn,
            String appellant, String respondent, Long actor) {
        caseAccess.requireCase(caseId);
        if (awardId != null) {
            Award award = awards.findById(awardId)
                    .orElseThrow(() -> ResourceNotFoundException.of("Award", awardId));
            if (!caseId.equals(award.caseId())) {
                throw new ValidationException("Award does not belong to case " + caseId);
            }
        }
        Appeal saved = appeals.save(Appeal.file(
                caseId, awardId, forum, appealNumber, filedOn, appellant, respondent, actor));
        events.publishEvent(new AppealFiledEvent(saved.id(), saved.caseId(), saved.forum().name()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Appeal get(Long appealId) {
        Appeal appeal = require(appealId);
        caseAccess.requireCaseRead(appeal.caseId());
        return appeal;
    }

    @Transactional(readOnly = true)
    public List<Appeal> listByCase(Long caseId) {
        caseAccess.requireCaseRead(caseId);
        return appeals.findByCaseId(caseId);
    }

    /** Read-only helper used by workflow gates; no access check is performed here. */
    @Transactional(readOnly = true)
    public Optional<Appeal> activeStay(Long caseId) {
        return appeals.findActiveStay(caseId);
    }

    @Transactional
    public Appeal admit(Long appealId, Long actor) {
        return transition(appealId, "ADMITTED", appeal -> appeal.admit(actor));
    }

    @Transactional
    public Appeal grantStay(Long appealId, LocalDate grantedOn, String orderReference, Long actor) {
        return transition(appealId, "STAY_GRANTED",
                appeal -> appeal.grantStay(grantedOn, orderReference, actor));
    }

    @Transactional
    public Appeal modifyStay(Long appealId, String note, Long actor) {
        return transition(appealId, "STAY_MODIFIED", appeal -> appeal.modifyStay(note, actor));
    }

    @Transactional
    public Appeal liftStay(Long appealId, LocalDate liftedOn, Long actor) {
        return transition(appealId, "STAY_LIFTED", appeal -> appeal.liftStay(liftedOn, actor));
    }

    @Transactional
    public Appeal dispose(Long appealId, LocalDate disposalDate, String outcome, Long actor) {
        return transition(appealId, "DISPOSED", appeal -> appeal.dispose(disposalDate, outcome, actor));
    }

    @Transactional
    public Appeal remand(Long appealId, LocalDate disposalDate, String remandOrderReference, Long actor) {
        return transition(appealId, "REMANDED",
                appeal -> appeal.remand(disposalDate, remandOrderReference, actor));
    }

    @Transactional
    public Appeal withdraw(Long appealId, String reason, Long actor) {
        return transition(appealId, "WITHDRAWN", appeal -> appeal.withdraw(reason, actor));
    }

    private Appeal transition(Long appealId, String transition, Consumer<Appeal> change) {
        Appeal appeal = require(appealId);
        caseAccess.requireCase(appeal.caseId());
        change.accept(appeal);
        Appeal saved = appeals.save(appeal);
        events.publishEvent(new AppealStatusChangedEvent(
                saved.id(), saved.caseId(), transition, saved.status().name()));
        return saved;
    }

    private Appeal require(Long appealId) {
        return appeals.findById(appealId)
                .orElseThrow(() -> ResourceNotFoundException.of("Appeal", appealId));
    }
}
