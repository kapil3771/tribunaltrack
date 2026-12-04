package com.tribunaltrack.shared.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * SEC-002: registers the validated secrets/credentials properties.
 *
 * <p>Binding {@link DatasourceCredentialsProperties} with its constraints makes a
 * missing database credential fail fast at startup with a clear, value-free
 * message, instead of surfacing later as a low-level JDBC connection error. The
 * JWT key material (identity) and PII encryption key (SEC-001) already validate
 * themselves and fail startup when absent or malformed.
 */
@Configuration
@EnableConfigurationProperties(DatasourceCredentialsProperties.class)
public class SecretsConfiguration {
}
