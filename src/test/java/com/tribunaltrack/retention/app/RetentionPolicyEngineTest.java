package com.tribunaltrack.retention.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tribunaltrack.retention.domain.RetentionAction;
import com.tribunaltrack.retention.domain.RetentionCategory;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RetentionPolicyEngineTest {

    private static final Instant NOW = Instant.parse("2026-10-08T00:00:00Z");

    private RetentionProperties enabled(Map<String, Duration> categories) {
        RetentionProperties properties = new RetentionProperties();
        properties.setEnabled(true);
        properties.setCategories(categories);
        return properties;
    }

    @Test
    void disabledByDefaultPerformsNothing() {
        RetentionPolicyEngine engine = new RetentionPolicyEngine(new RetentionProperties());
        assertFalse(engine.executionEnabled());
        assertFalse(engine.decide(RetentionCategory.CASE_RECORD, NOW).actionable());
        assertEquals(RetentionAction.NONE, engine.decide(RetentionCategory.CASE_RECORD, NOW).action());
    }

    @Test
    void configuredCategoryYieldsArchiveCutoff() {
        RetentionPolicyEngine engine =
                new RetentionPolicyEngine(enabled(Map.of("CASE_RECORD", Duration.ofDays(3650))));
        RetentionDecision decision = engine.decide(RetentionCategory.CASE_RECORD, NOW);
        assertTrue(decision.actionable());
        assertEquals(RetentionAction.ARCHIVE, decision.action());
        assertEquals(NOW.minus(Duration.ofDays(3650)), decision.cutoff());
    }

    @Test
    void unconfiguredCategoryRemainsNone() {
        RetentionPolicyEngine engine =
                new RetentionPolicyEngine(enabled(Map.of("CASE_RECORD", Duration.ofDays(3650))));
        RetentionDecision decision = engine.decide(RetentionCategory.DOCUMENT, NOW);
        assertFalse(decision.actionable());
        assertNull(decision.cutoff());
    }
}
