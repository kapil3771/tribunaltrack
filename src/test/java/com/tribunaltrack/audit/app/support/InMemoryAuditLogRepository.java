package com.tribunaltrack.audit.app.support;

import com.tribunaltrack.audit.app.AuditHashChain;
import com.tribunaltrack.audit.domain.model.AuditLog;
import com.tribunaltrack.audit.domain.repository.AuditLogRepository;
import com.tribunaltrack.audit.domain.repository.AuditSearchCriteria;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Test double for {@link AuditLogRepository} that reproduces the adapter's
 * observable chain behaviour (head lookup, previous-hash linkage, strictly
 * increasing timestamps).
 *
 * <p>Appends are serialized here only so the double is usable from concurrent
 * tests; this is NOT the production concurrency guarantee, which comes from the
 * PostgreSQL advisory transaction lock in {@code AuditPersistenceAdapter} and is
 * exercised only against a real database.
 */
public class InMemoryAuditLogRepository implements AuditLogRepository {

    private final AuditHashChain chain;
    private final List<AuditLog> stored = new ArrayList<>();

    public InMemoryAuditLogRepository(AuditHashChain chain) {
        this.chain = chain;
    }

    @Override
    public synchronized AuditLog append(AuditLog unsealed) {
        AuditLog head = stored.isEmpty() ? null : stored.get(stored.size() - 1);
        String previousHash = head == null ? null : head.hash();
        Instant timestamp = unsealed.timestamp();
        if (head != null && !timestamp.isAfter(head.timestamp())) {
            timestamp = head.timestamp().plusNanos(1);
        }
        AuditLog sealed = chain.seal(unsealed.withChainPosition(previousHash, timestamp));
        stored.add(sealed);
        return sealed;
    }

    @Override
    public List<AuditLog> search(AuditSearchCriteria criteria, int page, int size) {
        List<AuditLog> newestFirst = new ArrayList<>(stored);
        java.util.Collections.reverse(newestFirst);
        int from = Math.min(page * size, newestFirst.size());
        int to = Math.min(from + size, newestFirst.size());
        return new ArrayList<>(newestFirst.subList(from, to));
    }

    @Override
    public long count(AuditSearchCriteria criteria) {
        return stored.size();
    }

    @Override
    public List<AuditLog> findAllOrdered() {
        return new ArrayList<>(stored);
    }
}
