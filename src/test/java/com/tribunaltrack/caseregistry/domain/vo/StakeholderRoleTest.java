package com.tribunaltrack.caseregistry.domain.vo;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class StakeholderRoleTest {

    @Test
    void shouldParseCaseInsensitive() {
        assertEquals(StakeholderRole.DRIVER, StakeholderRole.from("driver"));
        assertEquals(StakeholderRole.VICTIM, StakeholderRole.from("VICTIM"));
        assertEquals(StakeholderRole.CLAIMANT, StakeholderRole.from("Claimant"));
    }

    @Test
    void shouldRejectInvalid() {
        assertThrows(ValidationException.class, () -> StakeholderRole.from("UNKNOWN"));
    }

    @Test
    void shouldRejectBlank() {
        assertThrows(ValidationException.class, () -> StakeholderRole.from("  "));
    }
}
