package com.tribunaltrack.shared.security.pii;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the PII cipher from environment-supplied configuration and installs it for
 * the JPA converters (SEC-001). Constructing the cipher validates the key, so a
 * missing/malformed key aborts application startup.
 */
@Configuration
@EnableConfigurationProperties(PiiProperties.class)
public class PiiEncryptionConfig {

    @Bean
    public PiiCipher piiCipher(PiiProperties properties) {
        PiiCipher cipher = new PiiCipher(properties);
        PiiCipherHolder.install(cipher);
        return cipher;
    }
}
