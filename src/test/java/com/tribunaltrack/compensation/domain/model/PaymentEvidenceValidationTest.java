package com.tribunaltrack.compensation.domain.model;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaymentEvidenceValidationTest {
    @Test void completePinnedEvidenceIsRetained() {
        var source = new DisbursementPayment.Evidence(5L, 2, "c".repeat(64));
        assertEquals(5L, source.documentId());
        assertEquals(2, source.versionNumber());
        assertEquals("c".repeat(64), source.contentHash());
    }
    @Test void missingDocumentIsRejected() {
        assertThrows(ValidationException.class, () -> new DisbursementPayment.Evidence(null, 1, "c".repeat(64)));
    }
    @Test void nonpositiveVersionIsRejected() {
        for (int version : new int[] {0, -1})
            assertThrows(ValidationException.class, () -> new DisbursementPayment.Evidence(5L, version, "c".repeat(64)));
    }
    @Test void missingContentHashIsRejected() {
        for (String hash : new String[] {null, "", " "})
            assertThrows(ValidationException.class, () -> new DisbursementPayment.Evidence(5L, 1, hash));
    }
}
