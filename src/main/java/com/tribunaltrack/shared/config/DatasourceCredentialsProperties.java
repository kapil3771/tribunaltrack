package com.tribunaltrack.shared.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * SEC-002: the database credentials the application requires.
 *
 * <p>There are deliberately no defaults. {@code DB_USERNAME}/{@code DB_PASSWORD}
 * must be supplied externally (environment variables, an orchestrator secret, or a
 * secret manager). Binding is validated with JSR-303 constraints so a missing or
 * blank credential aborts application startup early with a message that names the
 * property — never the value.
 */
@Validated
@ConfigurationProperties(prefix = "spring.datasource")
public record DatasourceCredentialsProperties(
        @NotBlank(message = "DB_USERNAME (spring.datasource.username) must be configured") String username,
        @NotBlank(message = "DB_PASSWORD (spring.datasource.password) must be configured") String password) {
}
