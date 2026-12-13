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

/** V33 is additive: genuine V32 history, legacy finance/duplicate Owners, transaction rollback and repeat migrate. */
@Testcontainers
class FlywayV32AwardUpgradeIT {
    @Container private static final PostgreSQLContainer<?> POSTGRES=new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tribunaltrack_run2_upgrade_only").withUsername("run2_migration")
            .withPassword("synthetic-only").withReuse(false);
    private record Fixture(String schema,JdbcTemplate jdbc) {}
    private Flyway flyway(String schema,String target) {
        var config=Flyway.configure().dataSource(POSTGRES.getJdbcUrl(),POSTGRES.getUsername(),POSTGRES.getPassword())
                .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").cleanDisabled(true);
        if(target!=null)config.target(target);return config.load();
    }
    private Fixture atV32() {
        assertThat(POSTGRES.getMappedPort(5432)).isNotIn(5432,55432);
        String schema="award_"+UUID.randomUUID().toString().replace("-","");
        var datasource=new DriverManagerDataSource(POSTGRES.getJdbcUrl()+"&currentSchema="+schema,POSTGRES.getUsername(),POSTGRES.getPassword());
        var jdbc=new JdbcTemplate(datasource);
        assertThat(jdbc.queryForObject("select current_database()",String.class)).isEqualTo("tribunaltrack_run2_upgrade_only");
        assertThat(flyway(schema,"32").migrate().migrationsExecuted).isEqualTo(32);
        new ResourceDatabasePopulator(new ClassPathResource("db/fixtures/v30_stakeholder_legacy.sql")).execute(datasource);
        jdbc.update("""
                insert into compensation_computations(id,case_id,victim_person_id,case_type,items_json,total_amount,calculated_at,finalized)
                values(201,3,34,'INJURY','TREATMENT_EXPENSES=100.25',100.25,'2026-01-10T00:00:00Z',true)
                """);
        jdbc.update("""
                insert into awards(id,case_id,computation_id,basis,awarded_amount,status,award_date,interest_amount,reasons,finalized_by,created_at_domain)
                values(202,3,201,'CONSENT',100.25,'DISBURSED','2026-01-11',10,'Legacy reason पुरावा',102,'2026-01-10T00:00:00Z')
                """);
        jdbc.update("insert into award_deposits(id,award_id,amount,deposited_at,status,recorded_by) values(203,202,110.25,'2026-01-12','COMPLETE',102)");
        jdbc.update("insert into claimant_allocations(id,award_id,claimant_person_id,released_amount,protected_amount) values(204,202,34,110.25,0)");
        jdbc.update("""
                insert into disbursement_payments(id,award_id,case_id,recipient_person_id,recipient_name,amount,paid_on,payer,payment_method,payment_reference,status,recorded_by)
                values(205,202,3,34,'Synthetic claimant',110.25,'2026-01-13','Synthetic payer','NEFT','LEGACY-REF','MATCHED',102)
                """);
        return new Fixture(schema,jdbc);
    }
    private List<String> rows(JdbcTemplate jdbc,String table,String minus) {
        return jdbc.queryForList("select (to_jsonb(t)"+minus+")::text from "+table+" t order by (to_jsonb(t)::text)",String.class);
    }
    @Test void populatedV32UpgradesWithoutRewritingHistoryOrLegacyFinance() {
        var f=atV32();var jdbc=f.jdbc();
        var before=new LinkedHashMap<String,List<String>>();
        for(String table:List.of("users","persons","case_stakeholders","case_participants","form_submissions","form_copies","role_permissions",
                "award_deposits","claimant_allocations","compensation_computations","awards","disbursement_payments"))before.put(table,rows(jdbc,table,""));
        var history=jdbc.queryForList("select to_jsonb(h)::text from flyway_schema_history h order by installed_rank",String.class);
        var latest=flyway(f.schema(),"33");assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("33");assertThat(latest.validateWithResult().validationSuccessful).isTrue();
        before.forEach((table,snapshot)->{
            String minus=switch(table){case "compensation_computations"->" - 'scenario_name' - 'scenario_revision' - 'previous_computation_id' - 'input_basis_json'";
                case "awards"->" - 'draft_revision' - 'drafted_by'";
                case "disbursement_payments"->" - 'evidence_document_id' - 'evidence_version_number' - 'evidence_content_hash'";default->"";};
            assertThat(rows(jdbc,table,minus)).as(table).containsExactlyInAnyOrderElementsOf(snapshot);
        });
        assertThat(jdbc.queryForList("select to_jsonb(h)::text from flyway_schema_history h where version is null or version::int<=32 order by installed_rank",String.class)).isEqualTo(history);
        assertThat(jdbc.queryForObject("select count(*) from case_participants where case_id=3 and participant_role='OWNER' and revoked_at is null",Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from award_deposit_entries",Integer.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from award_draft_history",Integer.class)).isZero();
        // New named revisions coexist with the untouched finalized legacy computation.
        jdbc.update("""
                insert into compensation_computations(case_id,victim_person_id,case_type,items_json,total_amount,calculated_at,scenario_name,scenario_revision)
                values(3,34,'INJURY','TREATMENT_EXPENSES=120.25',120.25,now(),'Assessment',1),
                      (3,34,'INJURY','TREATMENT_EXPENSES=130.25',130.25,now(),'Assessment',2)
                """);
        assertThatThrownBy(()->jdbc.update("""
                insert into compensation_computations(case_id,victim_person_id,case_type,items_json,total_amount,calculated_at,scenario_name,scenario_revision)
                values(3,34,'INJURY','TREATMENT_EXPENSES=1',1,now(),'assessment',1)
                """)).hasMessageContaining("uq_comp_scenario_revision");
        assertThat(latest.migrate().migrationsExecuted).isZero();assertThat(latest.info().pending()).isEmpty();
    }
    @Test void failedV33RollsBackSchemaAndDoesNotRecordFalseSuccess() {
        var f=atV32();var jdbc=f.jdbc();var legacy=rows(jdbc,"compensation_computations","");
        jdbc.execute("create table award_reviews (id bigint primary key)"); // Deliberate disposable-fixture conflict midway through V33.
        assertThatThrownBy(()->flyway(f.schema(),"33").migrate()).hasMessageContaining("award_reviews");
        assertThat(jdbc.queryForObject("select count(*) from flyway_schema_history where version='33' and success",Integer.class)).isZero();
        assertThat(flyway(f.schema(),"32").info().current().getVersion().getVersion()).isEqualTo("32");
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_schema=? and table_name='compensation_computations' and column_name='scenario_name'",Integer.class,f.schema())).isZero();
        assertThat(jdbc.queryForObject("select count(*) from pg_constraint where connamespace=?::regnamespace and conname='uq_comp_case_victim'",Integer.class,f.schema())).isEqualTo(1);
        assertThat(rows(jdbc,"compensation_computations","")).isEqualTo(legacy);
    }
}
