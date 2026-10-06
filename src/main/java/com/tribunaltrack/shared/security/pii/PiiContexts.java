package com.tribunaltrack.shared.security.pii;

/**
 * Domain-separation contexts bound into the AES-GCM associated data (AAD) of each
 * encrypted PII field (SEC-001). Binding the logical column into the AAD means a
 * ciphertext moved to a different column fails authentication instead of silently
 * decrypting as the wrong field.
 *
 * <p>The strings are persisted implicitly through the ciphertext's AAD: renaming a
 * constant or moving data between columns requires re-encryption, not a migration
 * of plaintext.
 */
public final class PiiContexts {

    public static final String PERSON_AADHAAR = "persons.aadhaar_number";
    public static final String PERSON_PAN = "persons.pan_number";
    public static final String PERSON_MOBILE = "persons.mobile_number";
    public static final String PERSON_EMAIL = "persons.email";
    public static final String PERSON_ADDRESS = "persons.address";

    private PiiContexts() {
    }
}
