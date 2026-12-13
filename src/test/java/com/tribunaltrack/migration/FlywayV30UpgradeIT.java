package com.tribunaltrack.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Populated V30 upgrades and failure recovery using the actual V31 SQL. A new,
 * non-reusable container owns all data; every test creates a separate schema.
 * No application/environment datasource, fixed port, host mount or existing
 * database is used. Schemas are retained until Testcontainers removes its container.
 */
@Testcontainers
class FlywayV30UpgradeIT {

    private static final String DATABASE_NAME = "tribunaltrack_a2_migration";
    private static final String V31_RESOURCE = "db/migration/V31__stakeholder_workflow_permissions.sql";
    private static final List<String> REQUIRED_GRANTS = List.of(
            "IO:STAKEHOLDER_VERIFY", "OWNER:FORM_COPY_READ", "CLAIMANT:FORM_COPY_READ");

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName(DATABASE_NAME)
            .withUsername("a2_migration")
            .withPassword("disposable-test-only")
            .withReuse(false);

    private JdbcTemplate jdbc;
    private String schema;

    @BeforeEach
    void migrateToGenuineV30AndSeedSyntheticLegacyRecords() {
        assertThat(POSTGRES.isRunning()).as("a new isolated PostgreSQL container must be running").isTrue();
        schema = "a2_" + UUID.randomUUID().toString().replace("-", "");
        String url = POSTGRES.getJdbcUrl();
        var datasource = new DriverManagerDataSource(url + "&currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword());
        jdbc = new JdbcTemplate(datasource);
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo(DATABASE_NAME);

        Flyway atV30 = flyway("30");
        assertThat(atV30.migrate().migrationsExecuted).isEqualTo(30);
        assertThat(atV30.info().current().getVersion().getVersion()).isEqualTo("30");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version IS NOT NULL",
                Integer.class)).isEqualTo(30);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version='31'",
                Integer.class)).isZero();
        new ResourceDatabasePopulator(new ClassPathResource("db/fixtures/v30_stakeholder_legacy.sql"))
                .execute(datasource);
        assertThat(grants()).doesNotContainAnyElementsOf(REQUIRED_GRANTS);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 3, 7})
    void upgradesPreserveLegacyRecordsAndApplyOnlyMissingGrantsIdempotently(int existingGrants)
            throws IOException {
        // Exercise pristine V30, partially pre-granted roles, and all grants already present.
        for (int i = 0; i < REQUIRED_GRANTS.size(); i++) {
            if ((existingGrants & (1 << i)) != 0) {
                String[] grant = REQUIRED_GRANTS.get(i).split(":");
                jdbc.update("""
                        INSERT INTO role_permissions (role_id, permission_id)
                        SELECT r.id, p.id FROM roles r CROSS JOIN permissions p
                        WHERE r.role_name=? AND p.code=?
                        """, grant[0], grant[1]);
            }
        }
        Map<String, List<String>> recordsBefore = applicationRecords();
        List<String> historyBefore = history();
        Set<String> expectedGrants = new LinkedHashSet<>(grants());
        expectedGrants.addAll(REQUIRED_GRANTS);

        Flyway latest = flyway(null);
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
        assertLatest(latest);
        assertThat(applicationRecords()).as("all application rows except permission grants remain identical")
                .isEqualTo(recordsBefore);
        assertThat(historyThroughV30()).as("previous applied history is not rewritten").isEqualTo(historyBefore);
        assertThat(grants()).containsExactlyInAnyOrderElementsOf(expectedGrants);
        assertPermissionBoundaries();
        assertLegacyOwners();

        List<String> upgradedHistory = history();
        assertThat(latest.migrate().migrationsExecuted).as("normal startup rerun is a no-op").isZero();
        // Also prove the INSERT ... ON CONFLICT statements themselves tolerate replay.
        String correction = new ClassPathResource(V31_RESOURCE).getContentAsString(StandardCharsets.UTF_8);
        jdbc.execute(correction);
        jdbc.execute(correction);
        assertThat(history()).isEqualTo(upgradedHistory);
        assertThat(grants()).containsExactlyInAnyOrderElementsOf(expectedGrants);
        assertThat(applicationRecords()).isEqualTo(recordsBefore);
        assertLatest(latest);
    }

    @Test
    void failedV31RollsBackEarlierGrantAndDoesNotRecordSuccessThenRetriesWithoutRepair() {
        Map<String, List<String>> recordsBefore = applicationRecords();
        List<String> historyBefore = history();
        Set<String> grantsBefore = grants();
        // Fail inside the second V31 INSERT, after the IO grant has already executed.
        // This trigger exists only in the new container's per-test schema.
        jdbc.execute("""
                CREATE FUNCTION reject_a2_owner_copy_grant() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF NEW.role_id = (SELECT id FROM roles WHERE role_name='OWNER')
                       AND NEW.permission_id = (SELECT id FROM permissions WHERE code='FORM_COPY_READ') THEN
                        RAISE EXCEPTION 'A2 injected V31 failure after first grant';
                    END IF;
                    RETURN NEW;
                END;
                $$
                """);
        jdbc.execute("""
                CREATE TRIGGER reject_a2_owner_copy_grant BEFORE INSERT ON role_permissions
                FOR EACH ROW EXECUTE FUNCTION reject_a2_owner_copy_grant()
                """);

        Flyway latest = flyway(null);
        assertThatThrownBy(latest::migrate).isInstanceOf(FlywayException.class)
                .hasStackTraceContaining("A2 injected V31 failure after first grant");
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("30");
        assertThat(latest.info().pending()).hasSize(1);
        assertThat(latest.info().pending()[0].getVersion().getVersion()).isEqualTo("31");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version='31'",
                Integer.class)).as("neither a false success nor a failed history row remains").isZero();
        assertThat(history()).isEqualTo(historyBefore);
        assertThat(grants()).as("the first INSERT must roll back with the second").isEqualTo(grantsBefore);
        assertThat(applicationRecords()).isEqualTo(recordsBefore);
        assertLegacyOwners();

        // Remove only the injected test fault, then retry the unchanged migration.
        jdbc.execute("DROP TRIGGER reject_a2_owner_copy_grant ON role_permissions");
        jdbc.execute("DROP FUNCTION reject_a2_owner_copy_grant()");
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
        assertLatest(latest);
        assertPermissionBoundaries();
        assertThat(applicationRecords()).isEqualTo(recordsBefore);
        assertLegacyOwners();
    }

    private Flyway flyway(String target) {
        var configuration = Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("classpath:db/migration")
                .schemas(schema).defaultSchema(schema)
                .cleanDisabled(true).baselineOnMigrate(false).validateOnMigrate(true);
        // Keep A2's exact V30 → V31 and failure/retry regression when later migrations exist.
        configuration.target(target == null ? "31" : target);
        return configuration.load();
    }

    private void assertLatest(Flyway latest) {
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("31");
        assertThat(latest.info().pending()).isEmpty();
        assertThat(latest.validateWithResult().validationSuccessful).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version IS NOT NULL",
                Integer.class)).isEqualTo(31);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE NOT success",
                Integer.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE version='31' AND success",
                Integer.class)).isEqualTo(1);
    }

    private void assertPermissionBoundaries() {
        assertThat(rolesWith("STAKEHOLDER_VERIFY"))
                .containsExactlyInAnyOrder("ADMIN", "TRIBUNAL_CLERK", "IO");
        assertThat(rolesWith("FORM_COPY_READ"))
                .containsExactlyInAnyOrder("ADMIN", "TRIBUNAL_CLERK", "IO", "INSURANCE_OFFICER",
                        "SLSA_REP", "OWNER", "CLAIMANT");
        assertThat(grants()).doesNotContain("OWNER:FORM_COPY_MANAGE", "CLAIMANT:FORM_COPY_MANAGE");
    }

    private void assertLegacyOwners() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM case_stakeholders WHERE case_id=3 AND role='OWNER'",
                Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM case_participants "
                + "WHERE case_id=3 AND participant_role='OWNER' AND revoked_at IS NULL", Integer.class))
                .isEqualTo(2);
    }

    private Set<String> grants() {
        return new LinkedHashSet<>(jdbc.queryForList("""
                SELECT r.role_name || ':' || p.code FROM role_permissions rp
                JOIN roles r ON r.id=rp.role_id JOIN permissions p ON p.id=rp.permission_id
                ORDER BY r.role_name, p.code
                """, String.class));
    }

    private List<String> rolesWith(String permission) {
        return jdbc.queryForList("""
                SELECT r.role_name FROM role_permissions rp
                JOIN roles r ON r.id=rp.role_id JOIN permissions p ON p.id=rp.permission_id
                WHERE p.code=? ORDER BY r.role_name
                """, String.class, permission);
    }

    private Map<String, List<String>> applicationRecords() {
        Map<String, List<String>> records = new LinkedHashMap<>();
        for (String table : jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema=current_schema() AND table_type='BASE TABLE'
                  AND table_name NOT IN ('flyway_schema_history','role_permissions')
                ORDER BY table_name
                """, String.class)) {
            // Names originate from this container's catalog; quote SQL identifiers.
            records.put(table, jdbc.queryForList("SELECT to_jsonb(t)::text AS row_data FROM \""
                    + table.replace("\"", "\"\"") + "\" t ORDER BY row_data", String.class));
        }
        return records;
    }

    private List<String> history() {
        return jdbc.queryForList("SELECT to_jsonb(h)::text FROM flyway_schema_history h ORDER BY installed_rank",
                String.class);
    }

    private List<String> historyThroughV30() {
        return jdbc.queryForList("SELECT to_jsonb(h)::text FROM flyway_schema_history h "
                + "WHERE version IS NULL OR version::integer <= 30 ORDER BY installed_rank", String.class);
    }
}
