package com.tribunaltrack.retention.app;

import com.tribunaltrack.audit.app.AuditRecordRequest;
import com.tribunaltrack.audit.app.AuditService;
import com.tribunaltrack.audit.domain.vo.AuditSubject;
import com.tribunaltrack.retention.app.port.RetentionExecutionPort;
import com.tribunaltrack.retention.domain.LegalHold;
import com.tribunaltrack.retention.domain.RetentionCategory;
import com.tribunaltrack.retention.domain.repository.LegalHoldRepository;
import com.tribunaltrack.shared.exception.ResourceNotFoundException;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Retention application service (SEC-004, AUDIT-001). Two responsibilities:
 *
 * <ol>
 *   <li>Manage the legal-hold register that gates retention.</li>
 *   <li>Evaluate retention and, only when an approved policy is configured and
 *       no hold is active, delegate to the execution port — which by default is a
 *       no-op, so nothing is destroyed without an explicit implementation.</li>
 * </ol>
 */
@Service
public class RetentionService {

    private final LegalHoldRepository legalHolds;
    private final RetentionPolicyEngine engine;
    private final RetentionExecutionPort execution;
    private final AuditService audit;
    private final RetentionProperties properties;

    public RetentionService(LegalHoldRepository legalHolds, RetentionPolicyEngine engine,
            RetentionExecutionPort execution, AuditService audit, RetentionProperties properties) {
        this.legalHolds = legalHolds;
        this.engine = engine;
        this.execution = execution;
        this.audit = audit;
        this.properties = properties;
    }

    @Transactional
    public LegalHold placeHold(String subjectType, String subjectId, String reason, Long actorId) {
        LegalHold hold = legalHolds.save(LegalHold.place(subjectType, subjectId, reason, actorId, Instant.now()));
        audit.record(AuditRecordRequest.success("LEGAL_HOLD_PLACED",
                new AuditSubject("retention_legal_holds", String.valueOf(hold.id()))));
        return hold;
    }

    @Transactional
    public LegalHold releaseHold(Long holdId, String reason, Long actorId) {
        LegalHold hold = legalHolds.findById(holdId)
                .orElseThrow(() -> ResourceNotFoundException.of("LegalHold", holdId));
        LegalHold released = legalHolds.save(hold.release(actorId, reason, Instant.now()));
        audit.record(AuditRecordRequest.success("LEGAL_HOLD_RELEASED",
                new AuditSubject("retention_legal_holds", String.valueOf(holdId))));
        return released;
    }

    @Transactional(readOnly = true)
    public List<LegalHold> holdsForSubject(String subjectType, String subjectId) {
        return legalHolds.findBySubject(subjectType, subjectId);
    }

    @Transactional(readOnly = true)
    public RetentionPolicyView policy() {
        return new RetentionPolicyView(engine.executionEnabled(), engine.anonymisationEnabled(),
                properties.getCategories(), RetentionPolicyView.NOTICE);
    }

    /**
     * Evaluates and (when enabled, configured, and not held) applies retention to
     * one subject. Returns the decision so callers/operators can see why nothing
     * happened.
     */
    @Transactional
    public RetentionDecision apply(String categoryName, String subjectId, Instant now) {
        RetentionCategory category;
        try {
            category = RetentionCategory.valueOf(categoryName.trim().toUpperCase());
        } catch (RuntimeException invalid) {
            throw new com.tribunaltrack.shared.exception.ValidationException(
                    "Unknown retention category: " + categoryName);
        }
        RetentionDecision decision = engine.decide(category, now);
        if (!decision.actionable()) {
            return decision;
        }
        boolean held = legalHolds.findBySubject(category.name(), subjectId).stream().anyMatch(LegalHold::isActive);
        if (held) {
            audit.record(AuditRecordRequest.success("RETENTION_SKIPPED_LEGAL_HOLD",
                    new AuditSubject("retention_legal_holds", subjectId)));
            return RetentionDecision.none();
        }
        execution.archive(category, subjectId, decision.cutoff());
        audit.record(AuditRecordRequest.success("RETENTION_ARCHIVED",
                new AuditSubject("retention_" + category.name().toLowerCase(), subjectId)));
        return decision;
    }
}
