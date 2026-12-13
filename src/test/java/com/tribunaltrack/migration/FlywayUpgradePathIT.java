package com.tribunaltrack.migration;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * TEST-004 (upgrade path): an existing database whose schema is genuinely at
 * V17 must upgrade to the latest migration through Flyway's supported {@code target} mechanism,
 * and Hibernate {@code ddl-auto=validate} must accept the upgraded schema.
 *
 * <p>The container is migrated to <em>exactly</em> V17 (Flyway target) before the
 * Spring context is created; Spring's Flyway then applies the remaining migrations
 * (currently V18..V35) at startup, followed by Hibernate validation. The pre-state is real
 * versioned schema history produced by the project's own migrations — it is not a
 * fabricated or truncated baseline. A broken V18, or a V18 that leaves the schema
 * incompatible with the entities, fails context startup and this test.
 */
@SpringBootTest
@Testcontainers
class FlywayUpgradePathIT {

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("tribunaltrack_migration_upgrade")
                    .withUsername("tribunaltrack")
                    .withPassword("tribunaltrack");

    /** Version reached by the pre-upgrade migration stage; asserted in the test. */
    private static final String VERSION_BEFORE_UPGRADE;

    static {
        POSTGRES.start();
        Flyway uptoV17 = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .target("17")
                .load();
        uptoV17.migrate();
        VERSION_BEFORE_UPGRADE = uptoV17.info().current().getVersion().getVersion();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("security.jwt.private-key-location", () -> "classpath:keys/test-private.pem");
        registry.add("security.jwt.public-key-location", () -> "classpath:keys/test-public.pem");
        registry.add(
                "security.pii.encryption-key",
                () -> com.tribunaltrack.support.PostgresIntegrationTest.TEST_PII_ENCRYPTION_KEY);
    }

    @Autowired
    private Flyway flyway;

    @Test
    void upgradesFromV17ToLatestAndHibernateValidates() {
        assertThat(VERSION_BEFORE_UPGRADE)
                .as("pre-upgrade schema must genuinely be at V17")
                .isEqualTo("17");

        var info = flyway.info();
        assertThat(info.current().getVersion().getVersion())
                .as("upgrade must reach the latest migration (V35)")
                .isEqualTo("35");
        assertThat(info.pending())
                .as("no migration may be left pending after the upgrade")
                .isEmpty();
        assertThat(info.applied())
                .as("V1..V35 must all be present after the upgrade")
                .hasSize(35);
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(flyway.migrate().migrationsExecuted).as("repeat upgrade is a no-op").isZero();
    }
}
