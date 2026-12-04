package com.tribunaltrack.retention.app;

import java.time.Duration;
import java.util.Map;

/**
 * Operator-facing snapshot of the active retention policy. It deliberately
 * reports that execution requires an approved configuration so the API cannot be
 * misread as legal advice.
 */
public record RetentionPolicyView(boolean executionEnabled, boolean anonymisationEnabled,
        Map<String, Duration> categories, String notice) {

    static final String NOTICE =
            "Retention execution requires an approved policy/legal configuration; until then no data is archived or anonymised.";
}
