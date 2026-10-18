package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Joins the case's persons with its stakeholder role links into one row per person
 * (a person may hold several roles, e.g. owner-cum-driver). Pure logic, unit-testable.
 */
public final class ParticipantAssembler {

    private ParticipantAssembler() {
    }

    public static List<ParticipantRow> assemble(List<PersonRecord> persons, List<StakeholderLink> links) {
        Map<Long, List<String>> rolesByPerson = new LinkedHashMap<>();
        if (links != null) {
            for (StakeholderLink link : links) {
                if (link == null || link.personId() == null || link.role() == null) {
                    continue;
                }
                rolesByPerson.computeIfAbsent(link.personId(), key -> new ArrayList<>()).add(link.role());
            }
        }

        List<ParticipantRow> rows = new ArrayList<>();
        if (persons != null) {
            for (PersonRecord person : persons) {
                List<String> roles = rolesByPerson.getOrDefault(person.id(), List.of()).stream()
                        .distinct()
                        .sorted()
                        .toList();
                rows.add(new ParticipantRow(
                        person.id(),
                        person.name(),
                        roles,
                        person.mobile(),
                        person.email(),
                        person.address(),
                        person.aadhaarMasked(),
                        person.pan(),
                        person.verificationStatus(),
                        person.verifiedAt()));
            }
        }

        rows.sort(Comparator.comparing(
                row -> row.name() == null ? "" : row.name(), String.CASE_INSENSITIVE_ORDER));
        return rows;
    }
}
