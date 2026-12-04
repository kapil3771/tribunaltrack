package com.tribunaltrack.shared.security.pii;

import jakarta.persistence.AttributeConverter;

/**
 * Base {@link AttributeConverter} for a single encrypted {@code String} PII column
 * (SEC-001). Encryption happens on write to the database and decryption on read
 * from it, so the entity always holds plaintext in memory while the database holds
 * authenticated ciphertext.
 *
 * <p>Each concrete subclass returns a stable {@link #context()} used as AES-GCM
 * associated data, giving per-field domain separation.
 */
public abstract class AbstractPiiStringConverter implements AttributeConverter<String, String> {

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return PiiCipherHolder.require().encrypt(attribute, context());
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return PiiCipherHolder.require().decrypt(dbData, context());
    }

    /** Logical field context bound into the ciphertext's AAD. */
    protected abstract String context();
}
