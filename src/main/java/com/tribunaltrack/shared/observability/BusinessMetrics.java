package com.tribunaltrack.shared.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Metrics;

/**
 * Repository-level business metrics (OPS-004). These are registered on the
 * Micrometer global registry, which Spring Boot populates with the configured
 * registry (the Prometheus registry is on the runtime classpath). Being static
 * keeps instrumentation out of application constructors, so unit tests that
 * exercise services directly still run — a no-op global registry simply absorbs
 * the increments.
 *
 * <p>Counters are low-cardinality and carry no case or PII values. Alert
 * thresholds are documented in {@code docs/OPERATIONS_RUNBOOK.md}.
 */
public final class BusinessMetrics {

    private BusinessMetrics() {
    }

    private static Counter counter(String name, String... tags) {
        return Metrics.globalRegistry.counter(name, tags);
    }

    public static void notificationDispatched() {
        counter("tribunaltrack.notification.delivery", "state", "dispatched").increment();
    }

    public static void notificationRetryScheduled() {
        counter("tribunaltrack.notification.delivery", "state", "retry_scheduled").increment();
    }

    public static void notificationDeadLettered() {
        counter("tribunaltrack.notification.delivery", "state", "dead_lettered").increment();
    }

    public static void documentScanRejected() {
        counter("tribunaltrack.document.scan", "outcome", "infected").increment();
    }

    public static void documentScanUnavailable() {
        counter("tribunaltrack.document.scan", "outcome", "unavailable").increment();
    }

    public static void documentScanClean() {
        counter("tribunaltrack.document.scan", "outcome", "clean").increment();
    }

    public static void auditWriteFailure() {
        counter("tribunaltrack.audit.write_failure").increment();
    }

    public static void financialReconciliationFailure() {
        counter("tribunaltrack.financial.reconciliation_failure").increment();
    }

    public static void migrationFailure() {
        counter("tribunaltrack.migration.failure").increment();
    }
}
