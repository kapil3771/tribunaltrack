package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParticipantAssemblerTest {

    private final PersonRecord victim = new PersonRecord(
            1L, 10L, "Asha Verma", "12 MG Road", "9800000001", "asha@example.test", "XXXX-XXXX-1234",
            "ABCDE1234F", "VERIFIED", java.time.Instant.parse("2026-06-01T09:00:00Z"));
    private final PersonRecord owner = new PersonRecord(
            2L, 10L, "Bala Rao", null, null, null, null, null, "UNVERIFIED", null);

    @Test
    void joinsRolesOntoPersons() {
        List<StakeholderLink> links = List.of(
                new StakeholderLink(10L, 1L, "VICTIM"),
                new StakeholderLink(10L, 2L, "OWNER"),
                new StakeholderLink(10L, 2L, "DRIVER"));

        List<ParticipantRow> rows = ParticipantAssembler.assemble(List.of(victim, owner), links);

        assertEquals(2, rows.size());
        assertEquals("Asha Verma", rows.get(0).name());
        assertEquals(List.of("VICTIM"), rows.get(0).roles());
        assertEquals("VERIFIED", rows.get(0).verificationStatus());
        assertTrue(rows.get(0).isVerified());
        assertEquals("Bala Rao", rows.get(1).name());
        assertEquals(List.of("DRIVER", "OWNER"), rows.get(1).roles());
        assertFalse(rows.get(1).isVerified());
    }

    @Test
    void personWithNoRoleStillAppears() {
        List<ParticipantRow> rows = ParticipantAssembler.assemble(List.of(owner), List.of());

        assertEquals(1, rows.size());
        assertTrue(rows.get(0).roles().isEmpty());
    }

    @Test
    void duplicatesRolesAreCollapsedAndInputsAreNullSafe() {
        List<StakeholderLink> links = List.of(
                new StakeholderLink(10L, 1L, "CLAIMANT"),
                new StakeholderLink(10L, 1L, "CLAIMANT"));

        List<ParticipantRow> rows = ParticipantAssembler.assemble(List.of(victim), links);

        assertEquals(List.of("CLAIMANT"), rows.get(0).roles());
        assertTrue(ParticipantAssembler.assemble(null, null).isEmpty());
    }

    @Test
    void rowsAreSortedByPersonNameCaseInsensitively() {
        PersonRecord zed = new PersonRecord(3L, 10L, "zed khan", null, null, null, null, null,
                "UNVERIFIED", null);
        List<ParticipantRow> rows = ParticipantAssembler.assemble(List.of(zed, victim, owner), List.of());

        assertEquals("Asha Verma", rows.get(0).name());
        assertEquals("Bala Rao", rows.get(1).name());
        assertEquals("zed khan", rows.get(2).name());
    }
}
