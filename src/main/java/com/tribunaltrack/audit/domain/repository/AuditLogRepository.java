package com.tribunaltrack.audit.domain.repository;

import com.tribunaltrack.audit.domain.model.AuditLog;
import java.util.List;

/**
 * Append and read port for the immutable audit trail. There is deliberately no
 * update or delete operation (Blueprint §2/§9 append-only).
 */
public interface AuditLogRepository {

    /**
     * Appends one record to the global hash chain and returns the sealed row.
     * Implementations must serialize concurrent appends at the database
     * transaction level so two writers cannot claim the same chain head.
     */
    AuditLog append(AuditLog unsealed);

    /** One page of the trail, newest first, ordered by timestamp descending. */
    List<AuditLog> search(AuditSearchCriteria criteria, int page, int size);

    long count(AuditSearchCriteria criteria);

    /** The full chain in append order (oldest first), for integrity verification. */
    List<AuditLog> findAllOrdered();
}
