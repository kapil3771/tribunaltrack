package com.tribunaltrack;

import com.tribunaltrack.support.PostgresIntegrationTest;
import org.junit.jupiter.api.Test;

/**
 * Verifies the full application context starts and Flyway migrates the identity
 * schema against a real PostgreSQL container (Blueprint §1). Extends
 * {@link PostgresIntegrationTest} so the datasource and RS256 key material are
 * wired before the context loads.
 */
class TribunalTrackServerApplicationTests extends PostgresIntegrationTest {

    @Test
    void contextLoads() {
    }
}
