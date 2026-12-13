package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class CaseStatusTest {

    @Test
    void shouldParseCaseInsensitive() {
        assertEquals(CaseStatus.DRAFT, CaseStatus.from("draft"));
        assertEquals(CaseStatus.REGISTERED, CaseStatus.from("REGISTERED"));
    }

    @Test
    void shouldRejectInvalid() {
        assertThrows(ValidationException.class, () -> CaseStatus.from("PENDING"));
    }
}
