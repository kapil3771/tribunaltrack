package com.tribunaltrack.retention.infra;

import com.tribunaltrack.retention.app.port.RetentionExecutionPort;
import com.tribunaltrack.retention.domain.RetentionCategory;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Default {@link RetentionExecutionPort}: logs the intent and performs nothing.
 * It exists so enabling {@code app.retention.enabled} alone can never destroy or
 * mutate data — an approved implementation must be supplied explicitly.
 */
public class NoOpRetentionExecutionPort implements RetentionExecutionPort {

    private static final Logger log = LoggerFactory.getLogger(NoOpRetentionExecutionPort.class);

    @Override
    public void archive(RetentionCategory category, String subjectId, Instant cutoff) {
        log.info("Retention archival requested but no execution adapter is configured: category={} subject={} cutoff={}",
                category, subjectId, cutoff);
    }

    @Override
    public void anonymise(RetentionCategory category, String subjectId) {
        log.info("Retention anonymisation requested but no execution adapter is configured: category={} subject={}",
                category, subjectId);
    }
}
