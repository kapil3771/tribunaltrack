package com.tribunaltrack.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Base class for integration tests that need the full Spring context against a
 * real PostgreSQL instance (Blueprint §1 — Flyway owns the schema, Hibernate
 * validates it, so the schema path must be exercised against Postgres, not H2).
 *
 * <p>A single container is shared across every subclass for the whole test run
 * (static field, started once, never stopped — Ryuk reaps it). Datasource
 * coordinates and the RS256 test key material are bound via
 * {@link DynamicPropertySource} so no secrets live in {@code application.yml}
 * (checklist §3). Flyway runs {@code V1__baseline}/{@code V2__identity} on
 * first context start, which is precisely what the bare {@code @SpringBootTest}
 * could not do without a database.
 */
@SpringBootTest
@Testcontainers
public abstract class PostgresIntegrationTest {

    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("tribunaltrack")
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

        // RS256 key material for JWT — supplied from the checked-in test key pair
        // (classpath:keys/), mirroring how JwtAccessTokenServiceTest loads them.
        registry.add(
                "security.jwt.private-key-location", () -> "classpath:keys/test-private.pem");
        registry.add(
                "security.jwt.public-key-location", () -> "classpath:keys/test-public.pem");
    }
}
