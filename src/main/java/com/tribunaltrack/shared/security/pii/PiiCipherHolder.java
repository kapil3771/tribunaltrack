package com.tribunaltrack.shared.security.pii;

import java.util.Objects;

/**
 * Process-wide handle to the configured {@link PiiCipher} for JPA
 * {@link jakarta.persistence.AttributeConverter}s, which Hibernate instantiates
 * itself and therefore cannot constructor-inject. The single instance is installed
 * by {@link PiiEncryptionConfig} at startup; {@link #require()} fails closed if PII
 * protection was never initialised.
 */
public final class PiiCipherHolder {

    private static volatile PiiCipher cipher;

    private PiiCipherHolder() {
    }

    static void install(PiiCipher instance) {
        cipher = Objects.requireNonNull(instance, "cipher");
    }

    /** Returns the configured cipher or fails — never a plaintext fallback. */
    public static PiiCipher require() {
        PiiCipher current = cipher;
        if (current == null) {
            throw new IllegalStateException(
                    "PII encryption is not initialised; refusing to read or write protected fields");
        }
        return current;
    }

    /** Clears the installed cipher. Test-support only. */
    public static void clear() {
        cipher = null;
    }
}
