package com.tribunaltrack.shared.security.pii;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tribunaltrack.shared.exception.IntegrityException;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the AES-256-GCM PII cipher (SEC-001). Uses only synthetic values
 * and non-secret test keys; no real PII or production key material is involved.
 */
class PiiCipherTest {

    private static final String KEY_A = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String KEY_B = "ZmVkY2JhOTg3NjU0MzIxMGZlZGNiYTk4NzY1NDMyMTA=";
    private static final String CONTEXT = PiiContexts.PERSON_AADHAAR;
    private static final String SAMPLE = "234567890123";

    @Test
    void roundTripStoresCiphertextAndReturnsPlaintext() {
        PiiCipher cipher = new PiiCipher(KEY_A);

        String stored = cipher.encrypt(SAMPLE, CONTEXT);

        assertThat(stored).startsWith(PiiCipher.PREFIX);
        assertThat(stored).doesNotContain(SAMPLE);
        assertThat(cipher.isEncrypted(stored)).isTrue();
        assertThat(cipher.decrypt(stored, CONTEXT)).isEqualTo(SAMPLE);
    }

    @Test
    void freshNonceMakesCiphertextsDiffer() {
        PiiCipher cipher = new PiiCipher(KEY_A);

        String first = cipher.encrypt(SAMPLE, CONTEXT);
        String second = cipher.encrypt(SAMPLE, CONTEXT);

        assertThat(first).isNotEqualTo(second);
        assertThat(cipher.decrypt(second, CONTEXT)).isEqualTo(SAMPLE);
    }

    @Test
    void wrongKeyFailsAuthentication() {
        String stored = new PiiCipher(KEY_A).encrypt(SAMPLE, CONTEXT);

        assertThatThrownBy(() -> new PiiCipher(KEY_B).decrypt(stored, CONTEXT))
                .isInstanceOf(IntegrityException.class);
    }

    @Test
    void tamperedCiphertextIsRejected() {
        PiiCipher cipher = new PiiCipher(KEY_A);
        String stored = cipher.encrypt(SAMPLE, CONTEXT);

        assertThatThrownBy(() -> cipher.decrypt(flipOneCharacter(stored), CONTEXT))
                .isInstanceOf(IntegrityException.class);
    }

    @Test
    void ciphertextMovedToAnotherFieldIsRejected() {
        PiiCipher cipher = new PiiCipher(KEY_A);
        String stored = cipher.encrypt(SAMPLE, PiiContexts.PERSON_PAN);

        assertThatThrownBy(() -> cipher.decrypt(stored, PiiContexts.PERSON_AADHAAR))
                .isInstanceOf(IntegrityException.class);
        assertThat(cipher.decrypt(stored, PiiContexts.PERSON_PAN)).isEqualTo(SAMPLE);
    }

    @Test
    void malformedOrTruncatedEnvelopeIsRejected() {
        PiiCipher cipher = new PiiCipher(KEY_A);

        assertThatThrownBy(() -> cipher.decrypt(PiiCipher.PREFIX + "!!!not-base64!!!", CONTEXT))
                .isInstanceOf(IntegrityException.class);
        assertThatThrownBy(() -> cipher.decrypt(PiiCipher.PREFIX + "QUJD", CONTEXT))
                .isInstanceOf(IntegrityException.class);
    }

    @Test
    void legacyPlaintextPassesThroughForMigration() {
        PiiCipher cipher = new PiiCipher(KEY_A);

        assertThat(cipher.isEncrypted("legacy-plaintext")).isFalse();
        assertThat(cipher.decrypt("legacy-plaintext", CONTEXT)).isEqualTo("legacy-plaintext");
    }

    @Test
    void nullsPassThrough() {
        PiiCipher cipher = new PiiCipher(KEY_A);

        assertThat(cipher.encrypt(null, CONTEXT)).isNull();
        assertThat(cipher.decrypt(null, CONTEXT)).isNull();
    }

    @Test
    void missingMalformedOrWrongLengthKeyFailsFast() {
        assertThatThrownBy(() -> new PiiCipher((String) null)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PiiCipher("  ")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new PiiCipher("not base64 !!!")).isInstanceOf(IllegalStateException.class);
        // Base64 of 16 bytes — valid encoding, wrong key size.
        assertThatThrownBy(() -> new PiiCipher("MDEyMzQ1Njc4OWFiY2RlZg=="))
                .isInstanceOf(IllegalStateException.class);
    }

    private static String flipOneCharacter(String stored) {
        String body = stored.substring(PiiCipher.PREFIX.length());
        int index = body.length() / 2;
        char original = body.charAt(index);
        char replacement = original == 'A' ? 'B' : 'A';
        return PiiCipher.PREFIX + body.substring(0, index) + replacement + body.substring(index + 1);
    }
}
