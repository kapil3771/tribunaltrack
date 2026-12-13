package com.tribunaltrack.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * SEC-002: the database credentials are mandatory and are validated at startup.
 * These tests use only synthetic values; no real credential is involved.
 */
class DatasourceCredentialsPropertiesTest {

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(SecretsConfiguration.class);

    @Test
    void missingCredentialsFailStartupWithClearMessage() {
        runner.withPropertyValues("spring.datasource.url=jdbc:postgresql://localhost:5432/tribunaltrack")
                .run(context -> {
                    assertThat(context).hasFailed();
                    String message = fullMessage(context.getStartupFailure());
                    assertThat(message).contains("DB_USERNAME").contains("DB_PASSWORD");
                });
    }

    @Test
    void blankCredentialsFailStartup() {
        runner.withPropertyValues(
                        "spring.datasource.url=jdbc:postgresql://localhost:5432/tribunaltrack",
                        "spring.datasource.username=",
                        "spring.datasource.password=   ")
                .run(context -> {
                    assertThat(context).hasFailed();
                    String message = fullMessage(context.getStartupFailure());
                    assertThat(message).contains("must be configured");
                });
    }

    @Test
    void suppliedCredentialsBindWithoutFailure() {
        runner.withPropertyValues(
                        "spring.datasource.url=jdbc:postgresql://localhost:5432/tribunaltrack",
                        "spring.datasource.username=tribunaltrack",
                        "spring.datasource.password=synthetic-local-password")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(DatasourceCredentialsProperties.class).username())
                            .isEqualTo("tribunaltrack");
                });
    }

    private static String fullMessage(Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        for (Throwable t = throwable; t != null; t = t.getCause()) {
            sb.append(t.getMessage()).append(" | ");
        }
        return sb.toString();
    }
}
