package com.tribunaltrack.shared.security.pii;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.caseregistry.infra.persistence.converter.AadhaarPiiConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Fail-closed behaviour and round-trip of the JPA PII attribute converter (SEC-001). */
class PiiEncryptionConverterTest {

    private static final String KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @AfterEach
    void clearHolder() {
        PiiCipherHolder.clear();
    }

    @Test
    void converterIsUnusableUntilCipherIsInitialised() {
        PiiCipherHolder.clear();
        AadhaarPiiConverter converter = new AadhaarPiiConverter();

        assertThatThrownBy(() -> converter.convertToDatabaseColumn("234567890123"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> converter.convertToEntityAttribute("234567890123"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void converterRoundTripsWhenCipherIsInstalled() {
        PiiCipherHolder.install(new PiiCipher(KEY));
        AadhaarPiiConverter converter = new AadhaarPiiConverter();

        String stored = converter.convertToDatabaseColumn("234567890123");

        assertThat(stored).startsWith(PiiCipher.PREFIX);
        assertThat(converter.convertToEntityAttribute(stored)).isEqualTo("234567890123");
    }
}
