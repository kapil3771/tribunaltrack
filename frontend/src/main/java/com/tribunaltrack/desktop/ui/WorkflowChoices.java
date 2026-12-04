package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.cases.dto.PersonRecord;
import com.tribunaltrack.desktop.api.cases.dto.StakeholderLink;
import com.tribunaltrack.desktop.api.cases.dto.VehicleRecord;
import java.util.List;
import java.util.Set;

/** Display choices are sourced from the current case, never from caller-entered identifiers. */
final class WorkflowChoices {
    private WorkflowChoices() {}
    static List<CaptureDialog.Choice> persons(List<PersonRecord> people) {
        return people.stream().map(p -> new CaptureDialog.Choice(p.id(), p.name() + " (#" + p.id() + ")")).toList();
    }
    static List<CaptureDialog.Choice> persons(List<PersonRecord> people, List<StakeholderLink> links,
                                            Set<String> roles) {
        return persons(people.stream().filter(p -> links.stream().anyMatch(s -> p.id().equals(s.personId())
                && roles.contains(s.role()))).toList());
    }
    static List<CaptureDialog.Choice> vehicles(List<VehicleRecord> vehicles) {
        return vehicles.stream().map(v -> new CaptureDialog.Choice(v.id(), v.registrationNumber()
                + (v.offending() ? " — offending" : ""))).toList();
    }
}
