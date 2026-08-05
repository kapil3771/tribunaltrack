package com.tribunaltrack.caseregistry.domain.model;

import static org.junit.jupiter.api.Assertions.*;

import com.tribunaltrack.caseregistry.domain.vo.StakeholderRole;
import com.tribunaltrack.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;

class CaseStakeholderTest {

    @Test
    void shouldCreateStakeholderLink() {
        var link = CaseStakeholder.of(1L, 10L, StakeholderRole.DRIVER);

        assertEquals(1L, link.caseId());
        assertEquals(10L, link.personId());
        assertEquals(StakeholderRole.DRIVER, link.role());
    }

    @Test
    void shouldRejectWithoutCaseId() {
        assertThrows(ValidationException.class, () -> CaseStakeholder.of(null, 10L, StakeholderRole.VICTIM));
    }

    @Test
    void shouldRejectWithoutPersonId() {
        assertThrows(ValidationException.class, () -> CaseStakeholder.of(1L, null, StakeholderRole.CLAIMANT));
    }

    @Test
    void shouldRejectWithoutRole() {
        assertThrows(NullPointerException.class, () -> CaseStakeholder.of(1L, 10L, null));
    }

    @Test
    void shouldEnforceTripleEquality() {
        var s1 = CaseStakeholder.of(1L, 10L, StakeholderRole.DRIVER);
        var s2 = CaseStakeholder.of(1L, 10L, StakeholderRole.DRIVER);
        var s3 = CaseStakeholder.of(1L, 10L, StakeholderRole.OWNER);
        var s4 = CaseStakeholder.of(1L, 11L, StakeholderRole.DRIVER);

        assertEquals(s1, s2); // identical triple
        assertNotEquals(s1, s3); // different role
        assertNotEquals(s1, s4); // different person
        assertEquals(s1.hashCode(), s2.hashCode());
    }
}
