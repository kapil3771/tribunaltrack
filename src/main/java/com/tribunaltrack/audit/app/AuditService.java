package com.tribunaltrack.audit.app;

import com.tribunaltrack.audit.app.port.AuditActorProvider;
import com.tribunaltrack.audit.domain.model.AuditLog;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Append-only capture service (Blueprint §6 {@code AuditService}).
 *
 * <p>Each capture runs in its own transaction ({@code REQUIRES_NEW}) so an audit
 * row survives a producer rollback: the failure path is audited precisely when
 * the surrounding transaction is being rolled back. Chain appends are serialized
 * at the database transaction level by the repository adapter, not by an
 * in-memory lock.
 */
@Service
public class AuditService {

    private final AuditLogRepository logs;
    private final AuditHashChain chain;
    private final AuditActorProvider actors;

    public AuditService(AuditLogRepository logs, AuditHashChain chain, AuditActorProvider actors) {
        this.logs = logs;
        this.chain = chain;
        this.actors = actors;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog record(AuditRecordRequest request) {
        AuditLog unsealed = AuditLog.unsealed(request.subject(), request.action(), request.outcome(),
                resolveActor(request.userId()), Instant.now(), request.beforeValueJson(), request.afterValueJson(),
                request.errorCode(), request.errorMessage());
        return logs.append(unsealed);
    }

    private Long resolveActor(Long eventUserId) {
        return eventUserId != null ? eventUserId : actors.currentUserId();
    }

    /** Recomputes the whole chain and reports whether it is intact. */
    public boolean verifyChain() {
        return chain.verify(logs.findAllOrdered());
    }
}
