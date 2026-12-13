package com.tribunaltrack.migration;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * TEST-004 (clean-database path): a genuinely empty PostgreSQL 16 database must
 * migrate through every current Flyway migration (V1..V35) with no manual SQL or
 * schema edits, and the application's Hibernate {@code ddl-auto=validate} must
 * accept the resulting schema.
 *
 * <p>The validation is implicit but real: the {@link SpringBootTest} context runs
 * Flyway (from an empty database) and then Hibernate schema validation before any
 * test method executes. A failing migration or an incompatible final schema fails
 * context startup and therefore this test. The assertions below additionally pin
 * the exact migration range so a partially-applied schema cannot pass.
 *
 * <p>A dedicated container (never the shared {@code PostgresIntegrationTest} one)
 * keeps this scenario deterministic and isolated from other tests.
 */
@SpringBootTest
@Testcontainers
class FlywayMigrationIT {

    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("tribunaltrack_migration_clean")
                    .withUsername("tribunaltrack")
                    .withPassword("tribunaltrack");

    static {
        POSTGRES.start();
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

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void emptyDatabaseMigratesThroughAllMigrationsAndHibernateValidates() {
        var info = flyway.info();

        assertThat(info.current().getVersion().getVersion())
                .as("latest applied migration version")
                .isEqualTo("35");
        assertThat(info.pending())
                .as("no migration may be left pending after context startup")
                .isEmpty();
        assertThat(info.applied())
                .as("all 35 migrations V1..V35 must be applied from empty")
                .hasSize(35);
        assertThat(info.applied()[0].getVersion().getVersion())
                .as("first applied migration")
                .isEqualTo("1");
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE NOT success",
                Integer.class)).isZero();
    }

    @Test
    void freshInstallHasRequiredCopyReadAndOnlyAuthorizedVerificationGrants() {
        for (String grant : new String[] {"OWNER:FORM_COPY_READ", "CLAIMANT:FORM_COPY_READ",
                "IO:STAKEHOLDER_VERIFY", "ADMIN:STAKEHOLDER_VERIFY", "TRIBUNAL_CLERK:STAKEHOLDER_VERIFY"}) {
            String[] pair = grant.split(":");
            assertThat(jdbc.queryForObject("""
                    SELECT count(*) FROM role_permissions rp
                    JOIN roles r ON r.id=rp.role_id JOIN permissions p ON p.id=rp.permission_id
                    WHERE r.role_name=? AND p.code=?
                    """, Integer.class, pair[0], pair[1])).as(grant).isEqualTo(1);
        }
        assertThat(jdbc.queryForList("""
                SELECT r.role_name FROM role_permissions rp
                JOIN roles r ON r.id=rp.role_id JOIN permissions p ON p.id=rp.permission_id
                WHERE p.code='STAKEHOLDER_VERIFY'
                """, String.class)).containsExactlyInAnyOrder("IO", "ADMIN", "TRIBUNAL_CLERK");
    }
}
