package com.tribunaltrack.retention.app.port;

import com.tribunaltrack.retention.domain.RetentionCategory;
import java.time.Instant;

/**
 * Where an approved retention decision is carried out (SEC-004). The interface
 * exists so archival/anonymisation is an explicit, replaceable boundary rather
 * than code that deletes rows. The default adapter is a deliberate no-op; a real
 * implementation is only bound once an approved retention configuration exists.
 */
public interface RetentionExecutionPort {

    /** Move the subject to long-term archive. Must never destroy the record. */
    void archive(RetentionCategory category, String subjectId, Instant cutoff);

    /** Anonymise the subject while preserving referential and audit integrity. */
    void anonymise(RetentionCategory category, String subjectId);
}
