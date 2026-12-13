package com.tribunaltrack.migration;

import java.util.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;
import static org.assertj.core.api.Assertions.*;

@Testcontainers
class FlywayV33PaymentEvidenceUpgradeIT {
    @Container private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tribunaltrack_v34_disposable").withUsername("migration_test")
            .withPassword("synthetic-only").withReuse(false);
    private record Fixture(String schema, JdbcTemplate jdbc) {}
    private Flyway flyway(String schema, String target) {
        return Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(schema).defaultSchema(schema).locations("classpath:db/migration")
                .cleanDisabled(true).target(target).load();
    }
    private Fixture atV33() {
        assertThat(POSTGRES.getMappedPort(5432)).isNotIn(5432, 55432);
        String schema = "payment_" + UUID.randomUUID().toString().replace("-", "");
        var ds = new DriverManagerDataSource(POSTGRES.getJdbcUrl() + "&currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(ds);
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("tribunaltrack_v34_disposable");
        assertThat(flyway(schema, "33").migrate().migrationsExecuted).isEqualTo(33);
        new ResourceDatabasePopulator(new ClassPathResource("db/fixtures/v30_stakeholder_legacy.sql")).execute(ds);
        jdbc.update("""
                insert into compensation_computations(id,case_id,victim_person_id,case_type,items_json,total_amount,calculated_at)
                values(201,3,34,'INJURY','TREATMENT_EXPENSES=100',100,now())
                """);
        jdbc.update("""
                insert into awards(id,case_id,computation_id,basis,awarded_amount,status,created_at_domain)
                values(202,3,201,'CONSENT',100,'DISBURSEMENT_PENDING',now())
                """);
        jdbc.update("insert into documents(id,case_id,document_category,title,uploaded_by,status,created_at_domain) values(206,3,'OTHER','Synthetic evidence',102,'AVAILABLE',now())");
        return new Fixture(schema, jdbc);
    }
    private void insert(JdbcTemplate jdbc, int id, Long document, Integer version, String hash) {
        jdbc.update("""
                insert into disbursement_payments(id,award_id,case_id,recipient_name,amount,paid_on,payer,payment_method,status,recorded_by,
                    evidence_document_id,evidence_version_number,evidence_content_hash)
                values(?,202,3,'Synthetic recipient',1,'2026-10-24','Synthetic payer','NEFT','RECORDED',102,?,?,?)
                """, id, document, version, hash);
    }
    private Map<String, List<String>> businessRows(JdbcTemplate jdbc, String schema) {
        var result = new TreeMap<String, List<String>>();
        for (String table : jdbc.queryForList("select tablename from pg_tables where schemaname=? and tablename<>'flyway_schema_history'", String.class, schema))
            result.put(table, jdbc.queryForList("select to_jsonb(t)::text from " + table + " t order by to_jsonb(t)::text", String.class));
        return result;
    }
    @Test void upgradePreservesLegacyCompletePaymentsAssignmentsAndHistory() {
        var f = atV33(); var jdbc = f.jdbc();
        insert(jdbc, 210, null, null, null);
        insert(jdbc, 211, 206L, 1, "c".repeat(64));
        var before = businessRows(jdbc, f.schema());
        var history = jdbc.queryForList("select to_jsonb(h)::text from flyway_schema_history h order by installed_rank", String.class);
        var latest = flyway(f.schema(), "34");
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(businessRows(jdbc, f.schema())).isEqualTo(before);
        assertThat(jdbc.queryForList("select to_jsonb(h)::text from flyway_schema_history h where version is null or version::int<=33 order by installed_rank", String.class)).isEqualTo(history);
        assertThat(jdbc.queryForObject("select count(*) from case_participants where case_id=3 and participant_role='OWNER' and revoked_at is null", Integer.class)).isEqualTo(2);
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("34");
        assertThat(latest.validateWithResult().validationSuccessful).isTrue();
        assertThat(latest.migrate().migrationsExecuted).isZero();
    }
    @Test void allPartialEvidenceCombinationsAndNonpositiveVersionsAreRejected() {
        var f = atV33(); var jdbc = f.jdbc(); flyway(f.schema(), "34").migrate();
        for (int mask = 1; mask < 7; mask++) {
            Long document = (mask & 1) != 0 ? 206L : null;
            Integer version = (mask & 2) != 0 ? 1 : null;
            String hash = (mask & 4) != 0 ? "c".repeat(64) : null;
            assertThatThrownBy(() -> insert(jdbc, 220, document, version, hash)).hasMessageContaining("ck_payment_evidence");
        }
        for (int version : new int[] {0, -1})
            assertThatThrownBy(() -> insert(jdbc, 221, 206L, version, "c".repeat(64))).hasMessageContaining("ck_payment_evidence");
        insert(jdbc, 222, 206L, 1, "c".repeat(64));
        assertThatThrownBy(() -> jdbc.update("update disbursement_payments set evidence_version_number=null where id=222"))
                .hasMessageContaining("ck_payment_evidence");
    }
    @Test void existingNullVersionLoopholeAbortsMigrationAndRestoresOriginalConstraint() {
        var f = atV33(); var jdbc = f.jdbc();
        insert(jdbc, 230, 206L, null, "c".repeat(64)); // V33 accepts UNKNOWN, reproducing the actual bug.
        var before = businessRows(jdbc, f.schema());
        String original = jdbc.queryForObject("select pg_get_constraintdef(oid) from pg_constraint where connamespace=?::regnamespace and conname='ck_payment_evidence'", String.class, f.schema());
        assertThatThrownBy(() -> flyway(f.schema(), "34").migrate()).hasMessageContaining("ck_payment_evidence");
        assertThat(businessRows(jdbc, f.schema())).isEqualTo(before);
        assertThat(jdbc.queryForObject("select pg_get_constraintdef(oid) from pg_constraint where connamespace=?::regnamespace and conname='ck_payment_evidence'", String.class, f.schema())).isEqualTo(original);
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version='34'", Integer.class)).isZero();
    }
}
