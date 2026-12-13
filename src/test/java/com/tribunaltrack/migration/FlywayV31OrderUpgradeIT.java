package com.tribunaltrack.migration;

import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.assertj.core.api.Assertions.*;

/** Narrow V32 upgrade: the existing order lifecycle becomes persistable without rewriting records or V1–V31. */
@Testcontainers
class FlywayV31OrderUpgradeIT {
    @Container private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("tribunaltrack_run1_order_upgrade").withUsername("run1_order_test")
            .withPassword("synthetic-only").withReuse(false);

    @Test void v31UpgradePreservesLegacyRowsAndAllOrderConstraints() {
        String schema = "run1_" + UUID.randomUUID().toString().replace("-", "");
        var datasource = new DriverManagerDataSource(POSTGRES.getJdbcUrl() + "&currentSchema=" + schema,
                POSTGRES.getUsername(), POSTGRES.getPassword());
        var jdbc = new JdbcTemplate(datasource);
        assertThat(jdbc.queryForObject("select current_database()", String.class)).isEqualTo("tribunaltrack_run1_order_upgrade");
        var atV31 = Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target("31")
                .cleanDisabled(true).load();
        assertThat(atV31.migrate().migrationsExecuted).isEqualTo(31);
        new ResourceDatabasePopulator(new ClassPathResource("db/fixtures/v30_stakeholder_legacy.sql")).execute(datasource);
        jdbc.update("""
                insert into documents(id,case_id,document_category,title,uploaded_by,status,created_at_domain)
                values(120,3,'ORDER','Synthetic certified directions',102,'AVAILABLE',now())
                """);
        jdbc.update("""
                insert into reasoned_orders(id,case_id,order_type,title,order_date,reasoned_text,status,
                  pronounced_date,pronounced_by,recorded_by)
                values(130,3,'DIRECTIONS','Review directions','2026-10-23','Reviewed DAR','PRONOUNCED',
                  '2026-10-23','Synthetic Tribunal',102)
                """);
        List<String> orderBefore = jdbc.queryForList("select to_jsonb(o)::text from reasoned_orders o", String.class);
        List<String> ownersBefore = jdbc.queryForList("select to_jsonb(p)::text from case_participants p order by id", String.class);
        List<String> historyBefore = jdbc.queryForList("select to_jsonb(h)::text from flyway_schema_history h order by installed_rank", String.class);
        var latest = Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .schemas(schema).defaultSchema(schema).locations("classpath:db/migration").target("32").cleanDisabled(true).load();
        assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
        assertThat(latest.info().current().getVersion().getVersion()).isEqualTo("32");
        assertThat(latest.info().pending()).isEmpty();
        assertThat(jdbc.queryForList("select to_jsonb(o)::text from reasoned_orders o", String.class)).isEqualTo(orderBefore);
        assertThat(jdbc.queryForList("select to_jsonb(p)::text from case_participants p order by id", String.class)).isEqualTo(ownersBefore);
        assertThat(jdbc.queryForList("select to_jsonb(h)::text from flyway_schema_history h where version is null or version::int<=31 order by installed_rank",
                String.class)).isEqualTo(historyBefore);
        assertThat(jdbc.queryForObject("select count(*) from case_participants where case_id=3 and participant_role='OWNER' and revoked_at is null",
                Integer.class)).isEqualTo(2);
        assertThat(jdbc.queryForObject("select character_maximum_length from information_schema.columns where table_schema=? and table_name='reasoned_orders' and column_name='status'",
                Integer.class, schema)).isEqualTo(32);
        assertThatThrownBy(() -> jdbc.update("update reasoned_orders set status='CERTIFIED_COPY_ISSUED' where id=130"))
                .hasMessageContaining("ck_order_certified");
        jdbc.update("update reasoned_orders set status='CERTIFIED_COPY_ISSUED',certified_copy_document_id=120 where id=130");
        assertThat(jdbc.queryForObject("select status from reasoned_orders where id=130", String.class)).isEqualTo("CERTIFIED_COPY_ISSUED");
        assertThatThrownBy(() -> jdbc.update("update reasoned_orders set status='MADE_UP' where id=130"))
                .hasMessageContaining("ck_order_status");
        assertThat(latest.validateWithResult().validationSuccessful).isTrue();
        assertThat(latest.migrate().migrationsExecuted).isZero();
    }
}
