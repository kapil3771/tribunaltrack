package com.tribunaltrack.retention.app;

import com.tribunaltrack.retention.domain.RetentionAction;
import java.time.Instant;

/**
 * Outcome of evaluating the retention policy for one category.
 *
 * @param action the configured action ({@code NONE} when disabled/unconfigured)
 * @param cutoff records older than this instant are eligible, when action is not NONE
 */
public record RetentionDecision(RetentionAction action, Instant cutoff) {

    public static RetentionDecision none() {
        return new RetentionDecision(RetentionAction.NONE, null);
    }

    public boolean actionable() {
        return action != RetentionAction.NONE && cutoff != null;
    }
}
