package com.tribunaltrack.shared.security.pii;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * PII encryption configuration (SEC-001). The key is supplied from the environment
 * (never committed); see {@link PiiCipher} for the accepted format.
 *
 * @param encryptionKey      Base64-encoded 32-byte AES-256 key
 * @param backfillOnStartup  when {@code true}, run the one-off legacy plaintext
 *                           backfill on startup (default {@code false})
 */
@ConfigurationProperties(prefix = "security.pii")
public record PiiProperties(String encryptionKey, Boolean backfillOnStartup) {

    public boolean backfillOnStartupEnabled() {
        return Boolean.TRUE.equals(backfillOnStartup);
    }
}
