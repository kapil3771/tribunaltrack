package com.tribunaltrack.retention.app;

import com.tribunaltrack.retention.domain.RetentionAction;
import com.tribunaltrack.retention.domain.RetentionCategory;
import java.time.Duration;
import java.time.Instant;

/**
 * Pure evaluation of the retention configuration (SEC-004). It never mutates
 * data; {@link RetentionService} is the only component that consults this engine
 * before (optionally) delegating to the execution port.
 */
public class RetentionPolicyEngine {

    private final RetentionProperties properties;

    public RetentionPolicyEngine(RetentionProperties properties) {
        this.properties = properties;
    }

    public boolean executionEnabled() {
        return properties.isEnabled();
    }

    public boolean anonymisationEnabled() {
        return properties.isEnabled() && properties.isAnonymisationEnabled();
    }

    public RetentionDecision decide(RetentionCategory category, Instant now) {
        if (!properties.isEnabled() || category == null) {
            return RetentionDecision.none();
        }
        Duration retention = properties.getCategories().get(category.name());
        if (retention == null || retention.isZero() || retention.isNegative()) {
            return RetentionDecision.none();
        }
        return new RetentionDecision(RetentionAction.ARCHIVE, now.minus(retention));
    }
}
