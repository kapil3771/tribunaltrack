package com.tribunaltrack.caseregistry.app;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Runs the legacy-PII backfill on startup only when explicitly enabled via
 * {@code security.pii.backfill-on-startup=true} (SEC-001). Disabled by default so
 * normal boots never mutate data; an operator enables it for the one-off migration.
 */
@Component
@ConditionalOnProperty(name = "security.pii.backfill-on-startup", havingValue = "true")
public class PiiBackfillRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PiiBackfillRunner.class);

    private final PiiBackfillService backfill;

    public PiiBackfillRunner(PiiBackfillService backfill) {
        this.backfill = backfill;
    }

    @Override
    public void run(ApplicationArguments args) {
        int converted = backfill.encryptLegacyPersonPii();
        log.info("PII backfill-on-startup complete: {} value(s) converted", converted);
    }
}
