package com.tribunaltrack.shared.security.pii;

import com.tribunaltrack.shared.exception.IntegrityException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Authenticated application-level encryption for PII at rest (SEC-001).
 *
 * <p>Algorithm: AES-256-GCM (AEAD) via the JDK's {@code AES/GCM/NoPadding}, with a
 * fresh 96-bit random nonce per value and a 128-bit authentication tag. The stored
 * envelope is {@code "enc:v1:" + Base64(nonce || ciphertext || tag)}. The
 * {@code v1} prefix versions the envelope so a future key/algorithm change can be
 * rolled out alongside a backfill.
 *
 * <p>The 256-bit key is supplied as standard Base64 and validated at construction;
 * a missing, malformed or wrong-length key fails startup. There is deliberately
 * <strong>no plaintext fallback</strong>: any failure to initialise the cipher is
 * fatal for the protected fields.
 *
 * <p>This protects data at rest only. It is not a substitute for TLS, access
 * control, backups security, or production key management (tracked as SEC-002).
 */
public class PiiCipher {

    /** Envelope marker/version for application-encrypted values. */
    public static final String PREFIX = "enc:v1:";

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int KEY_BYTES = 32;
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec key;

    public PiiCipher(PiiProperties properties) {
        this(properties == null ? null : properties.encryptionKey());
    }

    /** Visible for tests and for explicit (non-Spring) wiring. */
    public PiiCipher(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException(
                    "PII encryption is not configured: set PII_ENCRYPTION_KEY to a Base64-encoded 32-byte key");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException("PII encryption key is not valid Base64", ex);
        }
        if (decoded.length != KEY_BYTES) {
            throw new IllegalStateException(
                    "PII encryption key must decode to exactly 32 bytes; got " + decoded.length);
        }
        this.key = new SecretKeySpec(decoded, "AES");
    }

    /** Whether {@code stored} is an application-encrypted envelope. */
    public boolean isEncrypted(String stored) {
        return stored != null && stored.startsWith(PREFIX);
    }

    /** Encrypts {@code plaintext} for the given field {@code context}; null passes through. */
    public String encrypt(String plaintext, String context) {
        if (plaintext == null) {
            return null;
        }
        byte[] nonce = new byte[NONCE_BYTES];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData(context));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] envelope = ByteBuffer.allocate(nonce.length + ciphertext.length)
                    .put(nonce)
                    .put(ciphertext)
                    .array();
            return PREFIX + Base64.getEncoder().encodeToString(envelope);
        } catch (GeneralSecurityException ex) {
            throw new IntegrityException("PII encryption failed", ex);
        }
    }

    /**
     * Decrypts an envelope for the given {@code context}. Values without the
     * {@link #PREFIX} are treated as legacy plaintext and returned unchanged so the
     * one-off backfill can migrate them; a tampered or wrong-context envelope fails
     * authentication and raises {@link IntegrityException} rather than returning it.
     */
    public String decrypt(String stored, String context) {
        if (stored == null) {
            return null;
        }
        if (!stored.startsWith(PREFIX)) {
            return stored;
        }
        byte[] envelope;
        try {
            envelope = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
        } catch (IllegalArgumentException ex) {
            throw new IntegrityException("Encrypted PII is not valid Base64 ciphertext", ex);
        }
        int minimum = NONCE_BYTES + (TAG_BITS / 8);
        if (envelope.length < minimum) {
            throw new IntegrityException("Encrypted PII is truncated");
        }
        byte[] nonce = new byte[NONCE_BYTES];
        System.arraycopy(envelope, 0, nonce, 0, NONCE_BYTES);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData(context));
            byte[] plaintext = cipher.doFinal(envelope, NONCE_BYTES, envelope.length - NONCE_BYTES);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (AEADBadTagException ex) {
            throw new IntegrityException(
                    "Encrypted PII failed authentication (wrong key, wrong field, or tampered data)", ex);
        } catch (GeneralSecurityException ex) {
            throw new IntegrityException("Encrypted PII could not be decrypted", ex);
        }
    }

    private static byte[] associatedData(String context) {
        return ("tribunaltrack:pii:v1:" + (context == null ? "" : context))
                .getBytes(StandardCharsets.UTF_8);
    }
}
